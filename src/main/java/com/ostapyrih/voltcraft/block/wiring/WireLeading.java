package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.network.WireLeadPayload;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd.Reach;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * A player leads one wire by hand: a click on a terminal fixes its start there, a click on the floor or wall next to
 * its end goes on from it, and a click on another terminal fixes it there. It lies where the player clicked, comes
 * straight off the screw, and joins nothing that was not clicked. Colour and size may change on the way: neither
 * decides what a wire joins.
 */
public final class WireLeading {
    /** Places across a block a wire is laid at: those of the screws. */
    private static final int[] PLACES = {3, 5, 8, 11, 13};
    /** Closer than this two wires side by side look like one. */
    private static final int APART = 2;
    private static final String KEY = "voltcraft.lead.";
    private static final List<Reach> REACHES = List.of(Reach.INNER, Reach.FLAT, Reach.OUTER);
    private static final Map<Player, Lead> LEADS = Collections.synchronizedMap(new WeakHashMap<>());
    /** The same on the player's side. Apart, because in singleplayer both sides run at once and the two players are equal. */
    private static final Map<Player, Lead> SHOWN = Collections.synchronizedMap(new WeakHashMap<>());

    private static Map<Player, Lead> leads(Player player) {
        return player.level().isClientSide() ? SHOWN : LEADS;
    }

    private WireLeading() {
    }

    /** The end of the wire a player is leading. @param from the device it starts at, if any */
    public record Lead(GlobalPos at, Direction face, int lane, @Nullable BlockPos from) {
        public static final StreamCodec<ByteBuf, Lead> STREAM_CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC, Lead::at,
            Direction.STREAM_CODEC, Lead::face, ByteBufCodecs.VAR_INT, Lead::lane, (at, face, lane) -> new Lead(at, face, lane, null));
    }

    private static void lead(Player player, @Nullable Lead lead) {
        show(player, lead);
        if (player instanceof ServerPlayer server && server.connection != null) {
            PacketDistributor.sendToPlayer(server, new WireLeadPayload(Optional.ofNullable(lead)));
        }
    }

    /** On the player's side: the server said which end is led now. */
    public static void show(Player player, @Nullable Lead lead) {
        if (lead == null) {
            leads(player).remove(player);
        } else {
            leads(player).put(player, lead);
        }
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
            if (!isEndpoint(event.getLevel(), pos, hit, wire, wire.color(stack))) {
                return;
            }
            if (event.getLevel() instanceof ServerLevel level) {
                clickEndpoint(level, player, stack, pos, side, hit);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        });
    }

    private static boolean isEndpoint(Level level, BlockPos pos, Vec3 hit, WireItem wire, @Nullable WireColor color) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof WiringBlockEntity) {
            return wireAt(level, pos, hit, wire, color) != null;
        }
        return entity instanceof WireHost || GridDevices.of(entity) != null || WireLaying.takesWires(level.getBlockState(pos));
    }

    /** The wire under the crosshair, if the one in hand can be joined to it. */
    @Nullable
    private static WireRun wireAt(Level level, BlockPos pos, Vec3 hit, WireItem wire, @Nullable WireColor color) {
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        WireRun run = wiring != null ? wiring.runAt(hit) : null;
        return run != null && WireLaying.canJoin(run, new WireRun(wire.type(), color, run.face(), null, null)) ? run : null;
    }

    /** A new piece of the wire in hand in the middle of {@code face}; null where it cannot lie. */
    @Nullable
    private static WireRun fresh(Level level, BlockPos pos, Direction face, WireItem wire, @Nullable WireColor color) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !WireLaying.isHeld(level, pos, face)) {
            return null;
        }
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        int lane = wiring != null ? wiring.freeLane(face, color) : level.getBlockState(pos).canBeReplaced() ? WireRun.laneOf(color) : -1;
        return lane < 0 ? null : new WireRun(wire.type(), color, face, null, null, List.of(), lane, new WireRun.Spot(8, 8, 8));
    }

    /** The wire the player leads, if the one in hand can go on from it; null once its end is joined or gone. */
    @Nullable
    private static Lead current(Level level, Player player, WireItem wire, @Nullable WireColor color) {
        Lead lead = leads(player).get(player);
        if (lead == null || lead.at().dimension() != level.dimension() || !level.isLoaded(lead.at().pos())) {
            return null;
        }
        WireRun end = endOf(level, lead);
        return end != null && canGrow(end) && WireLaying.canJoin(end, new WireRun(wire.type(), color, end.face(), null, null)) ? lead : null;
    }

    /** A single wire can branch anywhere, a mains cable only in a box. */
    private static boolean canGrow(WireRun run) {
        return run.hasLooseEnd() || !run.isCable();
    }

    /** A wire on {@code face} that is on the same screw already, so that another one can branch off it. */
    @Nullable
    private static WireRun onSame(ServerLevel level, BlockPos pos, Direction face, WireEnd screw, WireRun like) {
        WiringBlockEntity wiring = level.isLoaded(pos) ? WireLaying.at(level, pos) : null;
        return wiring == null ? null : wiring.runs().stream().filter(run -> run.face() == face && WireLaying.canJoin(run, like)
            && screw.equals(run.endOnBlock(screw.side()))).findFirst().orElse(null);
    }

    @Nullable
    private static WireRun endOf(Level level, Lead lead) {
        WiringBlockEntity wiring = WireLaying.at(level, lead.at().pos());
        return wiring != null ? wiring.run(lead.face(), lead.lane()) : null;
    }

    private static void remember(ServerLevel level, Player player, BlockPos pos, WireRun run, @Nullable BlockPos from) {
        lead(player, new Lead(GlobalPos.of(level.dimension(), pos.immutable()), run.face(), run.lane(), from));
    }

    private static boolean say(Player player, String key, ChatFormatting style) {
        player.displayClientMessage(Component.translatable(KEY + key).withStyle(style), true);
        return true;
    }

    /** Names the screw, for the colour of the wire says nothing about it. */
    private static boolean say(ServerLevel level, Player player, String key, ChatFormatting style, BlockPos pos, WireEnd screw) {
        BlockEntity entity = level.getBlockEntity(pos.relative(screw.side()));
        KernelAttachedBlock device = entity instanceof WireHost ? null : GridDevices.of(entity);
        Component name = screw.to() < 0 ? null : device != null ? device.getTerminalRoles()[screw.to()].text()
            : entity instanceof WireHost fixture && fixture.clamps().contains(WireColor.RED)
                ? (screw.to() == WireColor.RED.ordinal() ? TerminalRole.POSITIVE : TerminalRole.NEGATIVE).text()
                : entity instanceof WireHost fixture ? fixture.clampName(WireColor.values()[screw.to()])
                : Component.translatable("voltcraft.clamp." + WireColor.values()[screw.to()].getSerializedName());
        if (name == null) {
            return say(player, key, style);
        }
        player.displayClientMessage(Component.translatable(KEY + key + "_at", name).withStyle(style), true);
        return true;
    }

    private static boolean refuse(Player player, String key) {
        return !say(player, key, ChatFormatting.GOLD);
    }

    /**
     * A click on a device, fixture, switch, busbar, bare cable, ground rod or a wire.
     *
     * @return whether a wire now starts or ends there
     */
    public static boolean clickEndpoint(ServerLevel level, Player player, ItemStack stack, BlockPos target, Direction side, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor held = wire.color(stack);
        Lead lead = current(level, player, wire, held);
        WireRun there = wireAt(level, target, hit, wire, held);
        if (there != null) {
            if (!canGrow(there)) {
                return refuse(player, "branch_mains");
            }
            // Holding the button down clicks the block just laid as well.
            if (lead != null && (lead.at().pos().equals(target) && lead.face() == there.face() && lead.lane() == there.lane() || joinWire(level, player, lead, target, there))) {
                return !(lead.at().pos().equals(target) && lead.face() == there.face());
            }
            if (lead != null && touches(level, lead, target, there)) {
                return false;
            }
            remember(level, player, target, there, null);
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
        WireColor color = wire.color(stack);
        boolean terminal = false;
        for (Direction out : sides(level, target, side, hit)) {
            BlockPos pos = target.relative(out);
            for (Direction face : facesBeside(out)) {
                WireRun like = new WireRun(wire.type(), color, face, null, null);
                WireEnd screw = WireLaying.endAt(level, pos, like, out.getOpposite(), hit);
                if (screw == null) {
                    continue;
                }
                terminal = true;
                WireRun there = onSame(level, pos, face, screw, like);
                if (there != null) {
                    if (!canGrow(there)) {
                        return refuse(player, "branch_mains");
                    }
                    remember(level, player, pos, there, target);
                    return say(level, player, "start", ChatFormatting.AQUA, pos, screw);
                }
                WireRun run = fresh(level, pos, face, wire, color);
                if (run == null) {
                    continue;
                }
                put(level, pos, onto(level, pos, run, screw));
                remember(level, player, pos, run, target);
                pay(player, stack, 1);
                VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
                return say(level, player, "start", ChatFormatting.AQUA, pos, screw);
            }
        }
        return refuse(player, terminal ? "no_room" : wire.type() == ConductorType.LOW_VOLTAGE_CABLE ? "no_dc_terminal" : wire.isCable() ? "no_mains_terminal" : "no_terminal");
    }

    /** Leads the end of {@code run} to the block over {@code in}: straight to its screw where the wire can still be moved. */
    private static WireRun onto(ServerLevel level, BlockPos pos, WireRun run, WireEnd in) {
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos.relative(in.side())));
        List<Terminals.Screw> screws = device == null || run.isCable() || run.color() == WireColor.EARTH ? List.of()
            : Terminals.screwsFor(level, device, pos, in.side(), run.joined(in));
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

    /** Fixes the wire to the clicked screw if its end is right there, or one block before. */
    private static boolean end(ServerLevel level, Player player, ItemStack stack, Lead lead, BlockPos target, Direction side, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor color = wire.color(stack);
        WireRun tail = endOf(level, lead);
        BlockPos at = lead.at().pos();
        List<Direction> sides = sides(level, target, side, hit);
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            WireEnd screw = target.relative(out).equals(at) && isFreeEnd(tail, in) ? WireLaying.endAt(level, at, tail, in, hit) : null;
            if (screw != null) {
                put(level, at, onto(level, at, tail, screw));
                done(level, player, at);
                return say(level, player, "done", ChatFormatting.GREEN, at, screw);
            }
        }
        for (Direction out : sides) {
            Direction in = out.getOpposite();
            BlockPos pos = target.relative(out);
            for (Direction face : facesBeside(out)) {
                WireEnd way = wayTo(level, at, tail, pos, face);
                WireRun like = new WireRun(wire.type(), color, face, null, null);
                WireEnd screw = way == null || way.partner(at, tail.face()).end().side() == in ? null : WireLaying.endAt(level, pos, like, in, hit);
                if (screw == null) {
                    continue;
                }
                WireRun there = onSame(level, pos, face, screw, like);
                if (there != null && canGrow(there) && joinWire(level, player, lead, pos, there)) {
                    return say(level, player, "done", ChatFormatting.GREEN, pos, screw);
                }
                WireRun run = fresh(level, pos, face, wire, color);
                if (run == null) {
                    continue;
                }
                // A turn towards the device is made in line with the screw.
                WireRun aim = onto(level, pos, run, screw);
                WireRun last = goOn(level, at, tail, way, run, new Vec3(aim.at(Direction.Axis.X), aim.at(Direction.Axis.Y), aim.at(Direction.Axis.Z)));
                put(level, pos, onto(level, pos, last, screw));
                pay(player, stack, 1);
                done(level, player, pos);
                return say(level, player, "done", ChatFormatting.GREEN, pos, screw);
            }
        }
        return false;
    }

    /** The end of {@code run} that leads to {@code face} of {@code target} right next to it; null when it does not touch. */
    @Nullable
    private static WireEnd wayTo(Level level, BlockPos pos, WireRun run, BlockPos target, Direction face) {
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
     * @param next the new block of wire, not laid yet
     * @param click pixels from the corner of the new block space
     */
    private static WireRun goOn(ServerLevel level, BlockPos pos, WireRun tail, WireEnd way, WireRun next, Vec3 click) {
        Joint joint = joint(level, pos, tail, way, next, click);
        put(level, pos, joint.tail());
        return joint.next();
    }

    /** Two pieces of one wire, joined to each other. */
    private record Joint(WireRun tail, WireRun next) {
    }

    private static Joint joint(Level level, BlockPos pos, WireRun tail, WireEnd way, WireRun next, Vec3 click) {
        WireEnd.Partner place = way.partner(pos, tail.face());
        Direction.Axis across = across(tail, way);
        int line = tail.at(across);
        if (!tail.isCable() && !tail.ends().isEmpty() && tail.isFreeAlong(across)) {
            line = freeLine(level, place.pos(), place.face(), pos, tail, across, click.get(across));
            tail = tail.moved(across, line);
        }
        return new Joint(tail.joined(way.to(next.lane())), next.joined(place.end().to(tail.lane())).moved(across, line));
    }

    private static Direction.Axis across(WireRun run, WireEnd end) {
        return Direction.Axis.values()[3 - run.face().getAxis().ordinal() - end.side().getAxis().ordinal()];
    }

    /** The place nearest to the click that no other wire takes on either side of the edge. */
    private static int freeLine(Level level, BlockPos next, Direction nextFace, BlockPos pos, WireRun run, Direction.Axis axis, double wanted) {
        List<WireRun> others = new ArrayList<>();
        for (var place : List.of(Map.entry(pos, run.face()), Map.entry(next, nextFace))) {
            WiringBlockEntity wiring = WireLaying.at(level, place.getKey());
            if (wiring != null) {
                wiring.runs().stream().filter(other -> other.face() == place.getValue()
                    && !(place.getKey().equals(pos) && other.face() == run.face() && other.lane() == run.lane())).forEach(others::add);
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
        lead(player, null);
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_LAY);
        say(player, "done", ChatFormatting.GREEN);
        return true;
    }

    /** Whether the end of the wire is already joined to the one at {@code pos}. */
    private static boolean touches(ServerLevel level, Lead lead, BlockPos pos, WireRun run) {
        WireRun tail = endOf(level, lead);
        return tail.ends().stream().filter(end -> end.reach() != Reach.BLOCK && tail.laneAt(end) == run.lane())
            .map(end -> end.partner(lead.at().pos(), tail.face())).anyMatch(next -> next.pos().equals(pos) && next.face() == run.face());
    }

    /** Joins the end of the wire to another wire right next to it. */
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
        put(level, at, tail.joined(way.to(other.lane())));
        put(level, target, other.joined(back.to(tail.lane())));
        return done(level, player, target);
    }

    private static boolean isFreeEnd(WireRun run, Direction side) {
        return run.ends().stream().noneMatch(end -> end.side() == side);
    }

    /** One block of wire and where it lies. */
    public record Piece(BlockPos pos, WireRun run) {
    }

    /** What a click would lay, in order. @param goesOn whether it goes on from the wire the player leads */
    public record Preview(List<Piece> pieces, boolean goesOn) {
    }

    /**
     * What a click on a floor or wall lays: the next piece if it is right beside the end of the wire the player leads,
     * the riser and what is on top if it is one step up or down, or else the first piece of a new wire.
     *
     * @param tail receives the end of the wire as it is after that, if it goes on
     */
    @Nullable
    private static Preview plan(Level level, Player player, ItemStack stack, BlockPos pos, Direction face, Vec3 hit, @Nullable Lead lead, WireRun[] tail) {
        WireItem wire = (WireItem) stack.getItem();
        WireColor color = wire.color(stack);
        WireRun run = fresh(level, pos, face, wire, color);
        if (run == null) {
            return null;
        }
        Vec3 click = hit.subtract(Vec3.atLowerCornerOf(pos)).scale(16.0);
        if (lead != null) {
            BlockPos at = lead.at().pos();
            WireRun end = endOf(level, lead);
            WireEnd way = wayTo(level, at, end, pos, face);
            if (way != null) {
                Joint joint = joint(level, at, end, way, run, click);
                tail[0] = joint.tail();
                return new Preview(List.of(new Piece(pos, joint.next())), true);
            }
            Preview step = face == end.face() && hasTwo(player, stack) ? overStep(level, at, end, wire, color, new Piece(pos, run), click, tail) : null;
            if (step != null) {
                return step;
            }
        }
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (color != null && axis != face.getAxis()) {
                run = run.moved(axis, freeLine(level, pos, face, pos, run, axis, click.get(axis)));
            }
        }
        return new Preview(List.of(new Piece(pos, run)), false);
    }

    private static boolean hasTwo(Player player, ItemStack stack) {
        return player.hasInfiniteMaterials() || stack.getCount() > 1 || player.getInventory().countItem(stack.getItem()) > 1;
    }

    /** Up or down one step there is only one way: along its riser. */
    @Nullable
    private static Preview overStep(Level level, BlockPos at, WireRun end, WireItem wire, @Nullable WireColor color, Piece target, Vec3 click, WireRun[] tail) {
        for (Direction side : Direction.values()) {
            for (Reach reach : List.of(Reach.INNER, Reach.OUTER)) {
                WireEnd.Partner middle = next(level, at, end, side, reach);
                WireRun riser = middle != null ? fresh(level, middle.pos(), middle.face(), wire, color) : null;
                if (riser == null) {
                    continue;
                }
                WireEnd on = new WireEnd(middle.end().side().getOpposite(), reach == Reach.INNER ? Reach.OUTER : Reach.INNER);
                WireEnd.Partner top = next(level, middle.pos(), riser, on.side(), on.reach());
                if (top == null || !top.pos().equals(target.pos()) || top.face() != target.run().face()) {
                    continue;
                }
                Joint first = joint(level, at, end, new WireEnd(side, reach), riser, click);
                Joint second = joint(level, middle.pos(), first.next(), on, target.run(), click);
                tail[0] = first.tail();
                return new Preview(List.of(new Piece(middle.pos().immutable(), second.tail()), new Piece(target.pos(), second.next())), true);
            }
        }
        return null;
    }

    /** What a click at {@code hit} would lay; null when it lays nothing on a floor or wall. */
    @Nullable
    public static Preview preview(Level level, Player player, ItemStack stack, BlockHitResult hit) {
        WireItem wire = (WireItem) stack.getItem();
        BlockPos clicked = hit.getBlockPos();
        if (isEndpoint(level, clicked, hit.getLocation(), wire, wire.color(stack))) {
            return null;
        }
        WireItem.Surface surface = WireItem.surface(level, clicked, hit.getDirection(), hit.getLocation(), player.getDirection());
        Lead lead = current(level, player, wire, wire.color(stack));
        if (lead != null && lead.at().pos().equals(surface.pos()) && lead.face() == surface.face()) {
            return null;
        }
        return plan(level, player, stack, surface.pos(), surface.face(), hit.getLocation(), lead, new WireRun[1]);
    }

    /** A click on a floor or wall: goes on from the end of the wire the player leads if that is next to it, or begins a wire there. */
    public static boolean clickSurface(ServerLevel level, Player player, ItemStack stack, BlockPos pos, Direction face, Vec3 hit) {
        WireItem wire = (WireItem) stack.getItem();
        Lead lead = current(level, player, wire, wire.color(stack));
        if (lead != null && lead.at().pos().equals(pos) && lead.face() == face) {
            return false;
        }
        WireRun[] tail = new WireRun[1];
        Preview plan = plan(level, player, stack, pos, face, hit, lead, tail);
        if (plan == null) {
            return refuse(player, "no_room");
        }
        if (plan.goesOn()) {
            put(level, lead.at().pos(), tail[0]);
        }
        plan.pieces().forEach(piece -> put(level, piece.pos(), piece.run()));
        if (!plan.goesOn()) {
            say(player, "separate", ChatFormatting.GRAY);
        }
        remember(level, player, pos, plan.pieces().getLast().run(), plan.goesOn() ? lead.from() : null);
        pay(player, stack, plan.pieces().size());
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
