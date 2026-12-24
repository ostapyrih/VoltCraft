package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * A player leads one wire by hand: a click on a terminal fixes its start there, every click on a floor or wall
 * goes on from its end, and a click on another terminal fixes it there. It joins nothing that was not clicked.
 */
public final class WireLeading {
    /** Blocks one click may add: the next one, or round a corner that was skipped. */
    private static final int MAX_STEP = 3;
    /** This far from its end the player has left the wire and begins another. */
    private static final int LEFT_BEHIND = 12;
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

    /** Last block of a new stretch, the way back to its first, and the end that the block before gets. */
    private record Step(BlockPos pos, Direction face, WireEnd in, @Nullable Step before, WireEnd outOfBefore, int length) {
    }

    /** Comes before the windows of the devices. */
    public static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            Player player = event.getEntity();
            ItemStack stack = event.getItemStack();
            if (!(stack.getItem() instanceof WireItem wire) || player.isShiftKeyDown() || !player.mayBuild()) {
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

    /** The wire the player leads with what is in hand; null once its end is joined, gone or far behind. */
    @Nullable
    private static Lead current(ServerLevel level, Player player, WireItem wire, @Nullable WireColor color, BlockPos clicked) {
        Lead lead = LEADS.get(player);
        if (lead == null || lead.wire() != wire || lead.color() != color || lead.at().dimension() != level.dimension()
            || lead.at().pos().distManhattan(clicked) > LEFT_BEHIND || !level.isLoaded(lead.at().pos())) {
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
        return false;
    }

    private static boolean refuse(Player player, String key) {
        return say(player, key, ChatFormatting.GOLD);
    }

    /**
     * A click on a device, fixture, switch, busbar, bare cable, ground rod or the loose end of a wire.
     *
     * @return whether a wire now starts or ends there
     */
    public static boolean clickEndpoint(ServerLevel level, Player player, ItemStack stack, BlockPos target, Direction side, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor held = wire.color(stack);
        Lead lead = current(level, player, wire, held, target);
        WireRun loose = looseWire(level, target, hit, held);
        if (loose != null) {
            if (lead == null) {
                remember(level, player, target, loose.face(), wire, held, null);
                say(player, "start", ChatFormatting.AQUA);
                return true;
            }
            // Holding the button down clicks the block just laid as well.
            return !lead.at().pos().equals(target) && joinWire(level, player, stack, lead, target, loose);
        }
        if (lead != null) {
            return !target.equals(lead.from()) && end(level, player, stack, lead, target, side, hit);
        }
        return start(level, player, stack, target, side, hit);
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
                if (!isFree(level, pos, face, run.lane())) {
                    continue;
                }
                if (color != null) {
                    stack.set(VoltcraftDataComponents.WIRE_COLOR, color);
                }
                put(level, pos, run.joined(new WireEnd(out.getOpposite(), Reach.BLOCK)));
                remember(level, player, pos, face, wire, color, target);
                pay(player, stack, 1);
                VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
                say(player, "start", ChatFormatting.AQUA);
                return true;
            }
        }
        return refuse(player, terminal ? "no_room" : wire.isMains() ? "no_mains_terminal" : "no_terminal");
    }

    private static boolean end(ServerLevel level, Player player, ItemStack stack, Lead lead, BlockPos target, Direction side, Vec3 hit) {
        WireRun tail = endOf(level, lead);
        BlockPos at = lead.at().pos();
        boolean terminal = false;
        List<Direction> sides = sides(level, target, side, hit);
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            if (target.relative(out).equals(at) && tail.ends().stream().noneMatch(end -> end.side() == in)
                && WireLaying.reaches(level, at, tail, in)) {
                put(level, at, tail.joined(new WireEnd(in, Reach.BLOCK)));
                return done(level, player, at);
            }
        }
        Step best = null;
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            BlockPos pos = target.relative(out);
            for (Direction face : facesBeside(out)) {
                if (!WireLaying.reaches(level, pos, fresh(lead.wire(), lead.color(), face), in)) {
                    continue;
                }
                terminal = true;
                Step way = way(level, lead, tail, step -> step.pos().equals(pos) && step.face() == face && step.in().side() != in);
                if (way != null && (best == null || way.length() < best.length())) {
                    best = way;
                }
            }
        }
        if (best == null) {
            return refuse(player, terminal ? "too_far" : lead.color() == null ? "no_mains_terminal" : "no_terminal");
        }
        Direction in = null;
        for (Direction out : sides) {
            if (target.relative(out).equals(best.pos())) {
                in = out.getOpposite();
            }
        }
        return layWay(level, player, stack, lead, tail, best, new WireEnd(in, Reach.BLOCK)) && done(level, player, best.pos());
    }

    private static boolean done(ServerLevel level, Player player, BlockPos pos) {
        LEADS.remove(player);
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
        say(player, "done", ChatFormatting.GREEN);
        return true;
    }

    private static boolean joinWire(ServerLevel level, Player player, ItemStack stack, Lead lead, BlockPos target, WireRun other) {
        WireRun tail = endOf(level, lead);
        BlockPos at = lead.at().pos();
        for (Direction side : Direction.values()) {
            for (Reach reach : REACHES) {
                WireEnd.Partner next = next(level, at, tail, side, reach);
                if (next != null && next.pos().equals(target) && next.face() == other.face() && isFreeEnd(other, next.end())) {
                    put(level, at, tail.joined(new WireEnd(side, reach)));
                    put(level, target, other.joined(next.end()));
                    return done(level, player, target);
                }
            }
        }
        for (Direction side : Direction.values()) {
            for (Reach reach : REACHES) {
                WireEnd.Partner gap = next(level, target, other, side, reach);
                Step way = gap == null ? null : way(level, lead, tail,
                    step -> step.pos().equals(gap.pos()) && step.face() == gap.face() && step.in().side() != gap.end().side());
                if (way != null && layWay(level, player, stack, lead, tail, way, gap.end())) {
                    put(level, target, other.joined(new WireEnd(side, reach)));
                    return done(level, player, target);
                }
            }
        }
        return refuse(player, "too_far");
    }

    private static boolean isFreeEnd(WireRun run, WireEnd end) {
        return run.ends().stream().noneMatch(taken -> taken.side() == end.side());
    }

    /**
     * A click on a floor or wall: goes on from the end of the wire the player leads, or begins a wire there.
     *
     * @param anew begins a new one in any case
     */
    public static boolean clickSurface(ServerLevel level, Player player, ItemStack stack, BlockPos pos, Direction face, boolean anew) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor color = wire.color(stack);
        Lead lead = anew ? null : current(level, player, wire, color, pos);
        if (lead == null) {
            if (!WireLaying.lay(level, pos, face, wire.type(), color, false)) {
                return false;
            }
            WireLaying.leaveAlone(level, pos, fresh(wire, color, face));
            pay(player, stack, 1);
            remember(level, player, pos, face, wire, color, null);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
            return true;
        }
        if (lead.at().pos().equals(pos) && lead.face() == face) {
            return false;
        }
        WireRun tail = endOf(level, lead);
        if (!isFree(level, pos, face, tail.lane())) {
            return refuse(player, "no_room");
        }
        Step way = way(level, lead, tail, step -> step.pos().equals(pos) && step.face() == face);
        if (way == null) {
            return refuse(player, "too_far");
        }
        if (!layWay(level, player, stack, lead, tail, way, null)) {
            return false;
        }
        remember(level, player, pos, face, wire, color, lead.from());
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
        return true;
    }

    private static boolean layWay(ServerLevel level, Player player, ItemStack stack, Lead lead, WireRun tail, Step last, @Nullable WireEnd end) {
        if (!player.hasInfiniteMaterials() && player.getInventory().countItem(lead.wire()) < last.length()) {
            return refuse(player, "too_little");
        }
        WireEnd out = end;
        for (Step step = last; step != null; step = step.before()) {
            put(level, step.pos(), new WireRun(lead.wire().type(), lead.color(), step.face(), step.in(), out));
            out = step.outOfBefore();
        }
        put(level, lead.at().pos(), tail.joined(out));
        pay(player, stack, last.length());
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

    /** The shortest way from the end of the wire to the place {@code goal} accepts, at most {@link #MAX_STEP} blocks. */
    @Nullable
    private static Step way(ServerLevel level, Lead lead, WireRun tail, Predicate<Step> goal) {
        record Spot(BlockPos pos, Direction face, Direction in) {
        }
        ArrayDeque<Step> queue = new ArrayDeque<>();
        Set<Spot> seen = new HashSet<>();
        grow(level, lead.at().pos(), tail, null, queue);
        while (!queue.isEmpty()) {
            Step step = queue.poll();
            if (!seen.add(new Spot(step.pos(), step.face(), step.in().side())) || !isFree(level, step.pos(), step.face(), tail.lane())
                || crossesItself(step)) {
                continue;
            }
            if (goal.test(step)) {
                return step;
            }
            if (step.length() < MAX_STEP) {
                grow(level, step.pos(), new WireRun(tail.type(), tail.color(), step.face(), step.in(), null), step, queue);
            }
        }
        return null;
    }

    private static void grow(ServerLevel level, BlockPos pos, WireRun run, @Nullable Step before, ArrayDeque<Step> queue) {
        for (Direction side : Direction.values()) {
            for (Reach reach : REACHES) {
                WireEnd.Partner next = next(level, pos, run, side, reach);
                if (next != null) {
                    queue.add(new Step(next.pos(), next.face(), next.end(), before, new WireEnd(side, reach), before == null ? 1 : before.length() + 1));
                }
            }
        }
    }

    private static boolean crossesItself(Step last) {
        for (Step step = last.before(); step != null; step = step.before()) {
            if (step.pos().equals(last.pos()) && step.face() == last.face()) {
                return true;
            }
        }
        return false;
    }
}
