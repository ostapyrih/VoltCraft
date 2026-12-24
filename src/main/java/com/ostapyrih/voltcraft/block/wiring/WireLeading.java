package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd.Reach;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A player leads one wire by hand: a click on a terminal fixes its start there, a click on the floor or wall next to
 * its end goes on from it, and a click on another terminal fixes it there. It lies where the player clicked, comes
 * straight off the screw, and joins nothing that was not clicked.
 */
public final class WireLeading {
    /** Places across a block a wire is laid at: those of the screws. */
    private static final int[] PLACES = {3, 5, 8, 11, 13};
    /** Closer than this two wires side by side look like one. */
    private static final int APART = 2;
    private static final String KEY = "voltcraft.lead.";
    private static final List<Reach> REACHES = List.of(Reach.INNER, Reach.FLAT, Reach.OUTER);
    private static final List<WireColor> COLORS =
        List.of(WireColor.RED, WireColor.BLACK, WireColor.BROWN, WireColor.BLUE, WireColor.GREY);
    private static final Map<Player, Lead> LEADS = new WeakHashMap<>();

    private WireLeading() {
    }

    /** The end of the wire a player is leading. @param from the device it starts at, if any */
    private record Lead(GlobalPos at, Direction face, WireItem wire, @Nullable WireColor color, @Nullable BlockPos from) {
    }

    /** Comes before the windows of the devices. */
    public static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            Player player = event.getEntity();
            ItemStack stack = event.getItemStack();
            if (!(stack.getItem() instanceof WireItem wire) || !player.mayBuild()) {
                return;
            }
            BlockPos pos = event.getPos().immutable();
            Direction side = event.getHitVec().getDirection();
            Vec3 hit = event.getHitVec().getLocation();
            if (!isEndpoint(event.getLevel(), pos, hit, wire.color(stack))) {
                return;
            }
            if (event.getLevel() instanceof ServerLevel level) {
                clickEndpoint(level, player, stack, pos, side, hit);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        });
    }

    private static boolean isEndpoint(Level level, BlockPos pos, Vec3 hit, @Nullable WireColor color) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof WiringBlockEntity) {
            return looseWire(level, pos, hit, color) != null;
        }
        return entity instanceof WireHost || GridDevices.of(entity) != null || WireLaying.takesWires(level.getBlockState(pos));
    }

    @Nullable
    private static WireRun looseWire(Level level, BlockPos pos, Vec3 hit, @Nullable WireColor color) {
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        WireRun run = wiring != null ? wiring.runAt(hit) : null;
        return run != null && run.color() == color && run.hasLooseEnd() ? run : null;
    }

    private static WireRun fresh(WireItem wire, @Nullable WireColor color, Direction face) {
        return new WireRun(wire.type(), color, face, null, null);
    }

    /** The wire the player leads with what is in hand; null once its end is joined or gone. */
    @Nullable
    private static Lead current(ServerLevel level, Player player, WireItem wire, @Nullable WireColor color) {
        Lead lead = LEADS.get(player);
        if (lead == null || lead.wire() != wire || lead.color() != color || lead.at().dimension() != level.dimension()
            || !level.isLoaded(lead.at().pos())) {
            return null;
        }
        WireRun end = endOf(level, lead);
        return end != null && end.hasLooseEnd() ? lead : null;
    }

    @Nullable
    private static WireRun endOf(ServerLevel level, Lead lead) {
        WiringBlockEntity wiring = WireLaying.at(level, lead.at().pos());
        return wiring != null ? wiring.run(lead.face(), fresh(lead.wire(), lead.color(), lead.face()).lane()) : null;
    }

    private static void remember(ServerLevel level, Player player, BlockPos pos, Direction face, WireItem wire,
                                 @Nullable WireColor color, @Nullable BlockPos from) {
        LEADS.put(player, new Lead(GlobalPos.of(level.dimension(), pos.immutable()), face, wire, color, from));
    }

    private static boolean say(Player player, String key, ChatFormatting style) {
        player.displayClientMessage(Component.translatable(KEY + key).withStyle(style), true);
        return true;
    }

    private static boolean refuse(Player player, String key) {
        return !say(player, key, ChatFormatting.GOLD);
    }

    /**
     * A click on a device, fixture, switch, busbar, bare cable, ground rod or the loose end of a wire.
     *
     * @return whether a wire now starts or ends there
     */
    public static boolean clickEndpoint(ServerLevel level, Player player, ItemStack stack, BlockPos target, Direction side, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor held = wire.color(stack);
        Lead lead = current(level, player, wire, held);
        WireRun loose = looseWire(level, target, hit, held);
        if (loose != null) {
            // Holding the button down clicks the block just laid as well.
            if (lead != null && (lead.at().pos().equals(target) && lead.face() == loose.face() || joinWire(level, player, lead, target, loose))) {
                return !lead.at().pos().equals(target);
            }
            remember(level, player, target, loose.face(), wire, held, null);
            return say(player, "start", ChatFormatting.AQUA);
        }
        return lead != null && !target.equals(lead.from()) && end(level, player, stack, lead, target, side, hit)
            || start(level, player, stack, target, side, hit);
    }

    /** Sides of the clicked block a wire may come from: the one with the screw under the crosshair. */
    private static List<Direction> sides(ServerLevel level, BlockPos target, Direction side, Vec3 hit) {
        BlockEntity entity = level.getBlockEntity(target);
        Vec3 offset = hit.subtract(Vec3.atCenterOf(target));
        if (entity instanceof WireHost host && host.fixtureFace() != null) {
            List<Direction> edges = new ArrayList<>(List.of(Direction.values()));
            edges.removeIf(edge -> edge.getAxis() == host.fixtureFace().getAxis());
            edges.sort((a, b) -> Double.compare(along(offset, b), along(offset, a)));
            return edges;
        }
        KernelAttachedBlock device = GridDevices.of(entity);
        if (device != null && side.getAxis().isVertical()
            && !List.of(device.getTerminalPositions()).contains(target.relative(side)) && DeviceTerminal.at(device, side, hit) != null) {
            return List.of(Direction.getNearest(offset.x, 0.0, offset.z));
        }
        return List.of(side);
    }

    private static double along(Vec3 offset, Direction direction) {
        return offset.dot(Vec3.atLowerCornerOf(direction.getNormal()));
    }

    /** A click on a screw takes the colour an electrician would use there. */
    @Nullable
    private static WireColor colorFor(ServerLevel level, BlockPos target, Direction side, Vec3 hit, @Nullable WireColor held) {
        DeviceTerminal terminal = DeviceTerminal.at(GridDevices.of(level.getBlockEntity(target)), side, hit);
        if (held == null || held == WireColor.EARTH || terminal == null || held.fits(terminal.role())) {
            return held;
        }
        return COLORS.stream().filter(color -> color.fits(terminal.role())).findFirst().orElse(held);
    }

    /** On the floor if there is one, or else on the device itself, or on whatever is near. */
    private static List<Direction> facesBeside(Direction side) {
        List<Direction> faces = new ArrayList<>(List.of(Direction.DOWN, side.getOpposite()));
        for (Direction face : Direction.values()) {
            if (!faces.contains(face)) {
                faces.add(face);
            }
        }
        faces.remove(side);
        return faces;
    }

    private static boolean start(ServerLevel level, Player player, ItemStack stack, BlockPos target, Direction side, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor color = colorFor(level, target, side, hit, wire.color(stack));
        boolean terminal = false;
        for (Direction out : sides(level, target, side, hit)) {
            BlockPos pos = target.relative(out);
            for (Direction face : facesBeside(out)) {
                WireRun run = fresh(wire, color, face);
                if (!WireLaying.reaches(level, pos, run, out.getOpposite())) {
                    continue;
                }
                terminal = true;
                WireEnd in = new WireEnd(out.getOpposite(), Reach.BLOCK);
                WiringBlockEntity wiring = WireLaying.at(level, pos);
                WireRun there = wiring != null ? wiring.run(face, run.lane()) : null;
                if (there != null && there.goesTo(in) && there.hasLooseEnd()) {
                    remember(level, player, pos, face, wire, color, target);
                    dye(stack, color);
                    return say(player, "start", ChatFormatting.AQUA);
                }
                if (!isFree(level, pos, face, run.lane())) {
                    continue;
                }
                dye(stack, color);
                put(level, pos, onto(level, pos, run.moved(Direction.Axis.X, 8).moved(Direction.Axis.Y, 8).moved(Direction.Axis.Z, 8), in));
                remember(level, player, pos, face, wire, color, target);
                pay(player, stack, 1);
                VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
                return say(player, "start", ChatFormatting.AQUA);
            }
        }
        return refuse(player, terminal ? "no_room" : wire.isMains() ? "no_mains_terminal" : "no_terminal");
    }

    private static void dye(ItemStack stack, @Nullable WireColor color) {
        if (color != null) {
            stack.set(VoltcraftDataComponents.WIRE_COLOR, color);
        }
    }

    /** Leads the end of {@code run} to the block over {@code in}: straight to its screw where the wire can still be moved. */
    private static WireRun onto(ServerLevel level, BlockPos pos, WireRun run, WireEnd in) {
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos.relative(in.side())));
        List<Terminals.Screw> screws = device == null || run.isMains() || run.color() == WireColor.EARTH ? List.of()
            : Terminals.screwsFor(level, device, pos, in.side(), run);
        WireRun out = run;
        if (!screws.isEmpty()) {
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis != run.face().getAxis() && axis != in.side().getAxis() && run.isFreeAlong(axis)) {
                    out = out.moved(axis, (int) Math.round(screws.getFirst().at().get(axis)));
                }
            }
        }
        return out.joined(in);
    }

    /** Whether the player points at the screw this wire goes to, not at the one beside it. */
    private static boolean isMeant(ServerLevel level, BlockPos target, BlockPos outside, Direction side, Vec3 hit, @Nullable WireColor color) {
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(target));
        DeviceTerminal clicked = DeviceTerminal.at(device, side, hit);
        if (clicked == null || color == null || color == WireColor.EARTH) {
            return true;
        }
        int taken = Terminals.forWire(device, outside, color);
        return taken >= 0 && device.getTerminalRoles()[taken] == clicked.role();
    }

    /** Fixes the wire to the clicked block if its end is right there, or one block before. */
    private static boolean end(ServerLevel level, Player player, ItemStack stack, Lead lead, BlockPos target, Direction side, Vec3 hit) {
        WireRun tail = endOf(level, lead);
        BlockPos at = lead.at().pos();
        List<Direction> sides = sides(level, target, side, hit);
        sides = sides.stream().filter(out -> isMeant(level, target, target.relative(out), side, hit, lead.color())).toList();
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            if (target.relative(out).equals(at) && isFreeEnd(tail, in) && WireLaying.reaches(level, at, tail, in)) {
                put(level, at, onto(level, at, tail, new WireEnd(in, Reach.BLOCK)));
                return done(level, player, at);
            }
        }
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            BlockPos pos = target.relative(out);
            for (Direction face : facesBeside(out)) {
                WireEnd way = wayTo(level, at, tail, pos, face);
                if (way == null || way.partner(at, tail.face()).end().side() == in || !isFree(level, pos, face, tail.lane())
                    || !WireLaying.reaches(level, pos, fresh(lead.wire(), lead.color(), face), in)) {
                    continue;
                }
                WireEnd screw = new WireEnd(in, Reach.BLOCK);
                // A turn towards the device is made in line with the screw.
                WireRun aim = onto(level, pos, fresh(lead.wire(), lead.color(), face).moved(Direction.Axis.X, 8)
                    .moved(Direction.Axis.Y, 8).moved(Direction.Axis.Z, 8), screw);
                WireRun last = goOn(level, at, tail, way, new Vec3(aim.at(Direction.Axis.X), aim.at(Direction.Axis.Y), aim.at(Direction.Axis.Z)));
                put(level, pos, onto(level, pos, last, screw));
                pay(player, stack, 1);
                return done(level, player, pos);
            }
        }
        return false;
    }

    /** The end of {@code run} that leads to {@code face} of {@code target} right next to it; null when it does not touch. */
    @Nullable
    private static WireEnd wayTo(ServerLevel level, BlockPos pos, WireRun run, BlockPos target, Direction face) {
        for (Direction side : Direction.values()) {
            for (Reach reach : REACHES) {
                WireEnd.Partner next = next(level, pos, run, side, reach);
                if (next != null && next.pos().equals(target) && next.face() == face) {
                    return new WireEnd(side, reach);
                }
            }
        }
        return null;
    }

    /**
     * Joins the wire at {@code pos} to a new block of it over {@code way}. Straight on it keeps its line,
     * at a turn it takes the line the player clicked.
     *
     * @param click pixels from the corner of the new block space
     */
    private static WireRun goOn(ServerLevel level, BlockPos pos, WireRun tail, WireEnd way, Vec3 click) {
        WireEnd.Partner next = way.partner(pos, tail.face());
        Direction.Axis across = across(tail, way);
        int line = tail.at(across);
        if (!tail.isMains() && !tail.ends().isEmpty() && tail.isFreeAlong(across)) {
            line = freeLine(level, next.pos(), next.face(), pos, tail, across, click.get(across));
            tail = tail.moved(across, line);
        }
        put(level, pos, tail.joined(way));
        return new WireRun(tail.type(), tail.color(), next.face(), next.end(), null, new WireRun.Spot(8, 8, 8)).moved(across, line);
    }

    private static Direction.Axis across(WireRun run, WireEnd end) {
        return Direction.Axis.values()[3 - run.face().getAxis().ordinal() - end.side().getAxis().ordinal()];
    }

    /** The place nearest to the click that no other wire takes on either side of the edge. */
    private static int freeLine(ServerLevel level, BlockPos next, Direction nextFace, BlockPos pos, WireRun run, Direction.Axis axis, double wanted) {
        List<WireRun> others = new ArrayList<>();
        for (var place : List.of(Map.entry(pos, run.face()), Map.entry(next, nextFace))) {
            WiringBlockEntity wiring = WireLaying.at(level, place.getKey());
            if (wiring != null) {
                wiring.runs().stream().filter(other -> other.face() == place.getValue() && other.lane() != run.lane()).forEach(others::add);
            }
        }
        int best = -1;
        for (int place : PLACES) {
            if (others.stream().noneMatch(other -> Math.abs(other.at(axis) - place) < APART)
                && (best < 0 || Math.abs(place - wanted) < Math.abs(best - wanted))) {
                best = place;
            }
        }
        return best < 0 ? run.at(axis) : best;
    }

    private static boolean done(ServerLevel level, Player player, BlockPos pos) {
        LEADS.remove(player);
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
        say(player, "done", ChatFormatting.GREEN);
        return true;
    }

    /** Joins the end of the wire to another loose end right next to it. */
    private static boolean joinWire(ServerLevel level, Player player, Lead lead, BlockPos target, WireRun other) {
        WireRun tail = endOf(level, lead);
        BlockPos at = lead.at().pos();
        WireEnd way = wayTo(level, at, tail, target, other.face());
        WireEnd back = way != null ? way.partner(at, tail.face()).end() : null;
        if (back == null || !isFreeEnd(other, back.side())) {
            return false;
        }
        Direction.Axis across = across(tail, way);
        if (tail.isFreeAlong(across)) {
            tail = tail.moved(across, other.at(across));
        } else if (other.isFreeAlong(across)) {
            other = other.moved(across, tail.at(across));
        }
        put(level, at, tail.joined(way));
        put(level, target, other.joined(back));
        return done(level, player, target);
    }

    private static boolean isFreeEnd(WireRun run, Direction side) {
        return run.ends().stream().noneMatch(end -> end.side() == side);
    }

    /** A click on a floor or wall: goes on from the end of the wire the player leads if that is next to it, or begins a wire there. */
    public static boolean clickSurface(ServerLevel level, Player player, ItemStack stack, BlockPos pos, Direction face, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor color = wire.color(stack);
        Lead lead = current(level, player, wire, color);
        if (lead != null && lead.at().pos().equals(pos) && lead.face() == face) {
            return false;
        }
        WireRun run = fresh(wire, color, face);
        if (!isFree(level, pos, face, run.lane())) {
            return refuse(player, "no_room");
        }
        Vec3 click = hit.subtract(Vec3.atLowerCornerOf(pos)).scale(16.0);
        WireRun tail = lead != null ? endOf(level, lead) : null;
        WireEnd way = lead != null ? wayTo(level, lead.at().pos(), tail, pos, face) : null;
        if (way != null) {
            put(level, pos, goOn(level, lead.at().pos(), tail, way, click));
        } else {
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (color != null && axis != face.getAxis()) {
                    run = run.moved(axis, freeLine(level, pos, face, pos, run, axis, click.get(axis)));
                }
            }
            put(level, pos, run);
            say(player, "separate", ChatFormatting.GRAY);
        }
        remember(level, player, pos, face, wire, color, way != null ? lead.from() : null);
        pay(player, stack, 1);
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
        return true;
    }

    private static void pay(Player player, ItemStack stack, int count) {
        if (player.hasInfiniteMaterials()) {
            return;
        }
        net.minecraft.world.item.Item wire = stack.getItem();
        int inHand = Math.min(count, stack.getCount());
        stack.shrink(inHand);
        if (count > inHand) {
            player.getInventory().clearOrCountMatchingItems(item -> item.is(wire), count - inHand, player.inventoryMenu.getCraftSlots());
        }
    }

    private static void put(ServerLevel level, BlockPos pos, WireRun run) {
        if (WireLaying.at(level, pos) == null) {
            level.setBlock(pos, VoltcraftBlocks.WIRING.defaultBlockState()
                .setValue(WiringBlock.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER), Block.UPDATE_ALL);
        }
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        if (wiring != null) {
            wiring.put(run);
            WireLaying.leaveAlone(level, pos, run);
        }
    }

    /** Whether a wire can lie on {@code face} of the block space. */
    private static boolean isFree(Level level, BlockPos pos, Direction face, int lane) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
            return false;
        }
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        return (wiring != null ? wiring.hasRoom(face, lane) : level.getBlockState(pos).canBeReplaced()) && WireLaying.isHeld(level, pos, face);
    }

    /** Place a loose end of {@code run} comes to over {@code side}; null when it cannot go that way. */
    @Nullable
    private static WireEnd.Partner next(Level level, BlockPos pos, WireRun run, Direction side, Reach reach) {
        if (side.getAxis() == run.face().getAxis() || run.ends().stream().anyMatch(end -> end.side() == side)) {
            return null;
        }
        if (reach == Reach.OUTER) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (!beside.canBeReplaced() && !(beside.getBlock() instanceof WiringBlock)) {
                return null;
            }
        }
        return new WireEnd(side, reach).partner(pos, run.face());
    }
}
