package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import net.minecraft.world.level.material.Fluids;
import java.util.Comparator;
import java.util.ArrayList;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.CopperBusbarBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd.Reach;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Laying and removing thin wires. Without a player a new wire joins loose ends of the same colour around it, then
 * terminals its colour belongs to; a player leads it instead, see {@link WireLeading}.
 */
public final class WireLaying {
    /** How well a block on one side of a wire takes it. */
    private enum Contact {
        NONE,
        /** Only when the player leads the wire right onto it. */
        BY_HAND,
        MATCH
    }

    private WireLaying() {
    }

    @Nullable
    public static WiringBlockEntity at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WiringBlockEntity wiring ? wiring : null;
    }

    static boolean isHeld(BlockGetter level, BlockPos pos, Direction face) {
        BlockPos support = pos.relative(face);
        BlockState state = level.getBlockState(support);
        return state.isFaceSturdy(level, support, face.getOpposite(), SupportType.CENTER)
            || state.getBlock() instanceof AbstractGridBlock || GridDevices.of(level.getBlockEntity(support)) != null
            || Relief.holds(level, pos, face);
    }

    /**
     * Lays one block of wire on {@code face} of {@code pos}.
     *
     * @param color null for a cable
     * @param automatic whether it joins what waits around it
     * @return false when there is no room or nothing to hold it
     */
    public static boolean lay(ServerLevel level, BlockPos pos, Direction face, ConductorType type,
                              @Nullable WireColor color, boolean automatic) {
        WireRun run = new WireRun(type, color, face, null, null);
        WiringBlockEntity wiring = at(level, pos);
        if (!isHeld(level, pos, face) || (wiring != null ? !wiring.hasRoom(face, run.lane()) : !level.getBlockState(pos).canBeReplaced())) {
            return false;
        }
        if (wiring == null) {
            level.setBlock(pos, VoltcraftBlocks.WIRING.defaultBlockState()
                .setValue(WiringBlock.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER), Block.UPDATE_ALL);
            wiring = at(level, pos);
            if (wiring == null) {
                return false;
            }
        }
        if (contact(level, pos, run, face) != Contact.NONE) {
            run = run.joined(new WireEnd(face, Reach.BLOCK));
        }
        if (automatic) {
            run = joinTerminals(level, pos, joinWires(level, pos, run, List.of(Direction.values()), false), EnumSet.allOf(Direction.class));
        }
        wiring.put(run);
        return true;
    }

    /** What the pliers did to one end of a wire. */
    public enum Turned {
        CUT, JOINED,
        /** Both ends lead elsewhere; one has to be cut first. */
        NO_FREE_END,
        NOTHING_THERE
    }

    /** The side of the block space that the point {@code hit} on the wire lies towards. */
    public static Direction sideAt(WireRun run, BlockPos pos, Vec3 hit) {
        Direction.Axis up = run.face().getAxis();
        Vec3 d = hit.subtract(Vec3.atLowerCornerOf(pos))
            .subtract(run.at(Direction.Axis.X) / 16.0, run.at(Direction.Axis.Y) / 16.0, run.at(Direction.Axis.Z) / 16.0).with(up, 0.0);
        if (d.length() < 0.12 && run.goesTo(new WireEnd(run.face(), Reach.BLOCK))) {
            return run.face();
        }
        return Direction.getNearest(d.x, d.y, d.z);
    }

    /** Cuts the wire where it goes on over {@code side}, or joins its loose end to what is there. */
    public static Turned turnEnd(ServerLevel level, BlockPos pos, WireRun run, Direction side) {
        WiringBlockEntity wiring = at(level, pos);
        if (wiring == null) {
            return Turned.NOTHING_THERE;
        }
        for (WireEnd end : run.ends()) {
            if (end.side() == side) {
                wiring.put(run.loosened(end));
                loosenPartner(level, pos, run, end);
                wiring.setCut(run, side, end.reach() == Reach.BLOCK);
                return Turned.CUT;
            }
        }
        if (!run.hasLooseEnd()) {
            return Turned.NO_FREE_END;
        }
        WireRun joined = joinWires(level, pos, run, List.of(side), true);
        if (joined.equals(run)) {
            Vec3 middle = Vec3.atLowerCornerOf(pos).add(run.at(Direction.Axis.X) / 16.0, run.at(Direction.Axis.Y) / 16.0, run.at(Direction.Axis.Z) / 16.0);
            WireEnd end = endAt(level, pos, run, side, middle);
            joined = end != null ? run.joined(end) : run;
        }
        if (joined.equals(run)) {
            return Turned.NOTHING_THERE;
        }
        wiring.setCut(run, side, false);
        wiring.put(joined);
        return Turned.JOINED;
    }

    /** @param any whether colour and size do not matter */
    private static WireRun joinWires(ServerLevel level, BlockPos pos, WireRun run, List<Direction> sides, boolean any) {
        for (Direction side : sides) {
            if (side.getAxis() == run.face().getAxis()) {
                continue;
            }
            for (Reach reach : List.of(Reach.INNER, Reach.FLAT, Reach.OUTER)) {
                WireEnd end = new WireEnd(side, reach);
                WireEnd.Partner partner = end.partner(pos, run.face());
                WiringBlockEntity host = level.isLoaded(partner.pos()) ? at(level, partner.pos()) : null;
                WireRun other = host != null ? host.run(partner.face(), run.lane()) : null;
                if (any && host != null && (other == null || !other.hasLooseEnd())) {
                    WireRun from = run;
                    other = host.runs().stream().filter(next -> next.face() == partner.face() && next.hasLooseEnd() && canJoin(from, next))
                        .findFirst().orElse(null);
                }
                if (!run.hasLooseEnd() || other == null || !other.hasLooseEnd()
                    || reach == Reach.OUTER && level.getBlockState(pos.relative(side)).isCollisionShapeFullBlock(level, pos.relative(side))) {
                    continue;
                }
                host.put(other.joined(partner.end().to(run.lane())));
                run = run.joined(end.to(other.lane()));
                break;
            }
        }
        return run;
    }

    private static WireRun joinTerminals(Level level, BlockPos pos, WireRun run, EnumSet<Direction> sides) {
        for (Direction side : straightFirst(level, pos, run, sides)) {
            WireEnd end = new WireEnd(side, Reach.BLOCK);
            if (run.hasLooseEnd() && !run.goesTo(end) && contact(level, pos, run, side) == Contact.MATCH) {
                run = run.joined(end);
            }
        }
        return run;
    }

    /** Among several terminals a wire goes straight through rather than round a corner. */
    private static List<Direction> straightFirst(Level level, BlockPos pos, WireRun run, EnumSet<Direction> sides) {
        List<Direction> out = new ArrayList<>(sides);
        List<WireEnd> ends = run.ends();
        out.sort(Comparator.comparing(side -> ends.isEmpty()
            ? contact(level, pos, run, side) != Contact.MATCH || contact(level, pos, run, side.getOpposite()) != Contact.MATCH
            : side != ends.getFirst().side().getOpposite()));
        return out;
    }

    /** Each sort of cable, earth wires and other single wires keep to their own kind. */
    static boolean canJoin(WireRun a, WireRun b) {
        return a.isCable() == b.isCable() && (!a.isCable() || a.type() == b.type()) && Earthing.isEarth(a) == Earthing.isEarth(b);
    }

    /**
     * The end of {@code run} on the block over {@code side}, on the screw or clamp nearest to {@code hit}; null when
     * that block takes no such wire there. The colour of a single wire does not matter.
     */
    @Nullable
    static WireEnd endAt(BlockGetter level, BlockPos pos, WireRun run, Direction side, Vec3 hit) {
        WireEnd end = new WireEnd(side, Reach.BLOCK);
        BlockPos target = pos.relative(side);
        BlockEntity entity = level.getBlockEntity(target);
        if (!run.isCable() && !Earthing.isEarth(run) && side != run.face().getOpposite()) {
            if (entity instanceof WireHost fixture && fixture.fixtureFace() != null) {
                List<WireColor> clamps = fixture.clamps();
                Direction right = FixtureBlock.right(fixture.fixtureFace().getOpposite());
                double across = hit.subtract(Vec3.atCenterOf(target)).dot(Vec3.atLowerCornerOf(right.getNormal()));
                // The plates are about ten pixels wide.
                int clamp = Math.clamp((int) Math.floor((across / 0.6 + 0.5) * clamps.size()), 0, clamps.size() - 1);
                end = end.to(clamps.get(clamp).ordinal());
            } else {
                KernelAttachedBlock device = entity instanceof WireHost ? null : GridDevices.of(entity);
                if (device != null) {
                    int terminal = Terminals.nearest(device, side.getOpposite(), hit);
                    if (terminal < 0) {
                        return null;
                    }
                    end = end.to(terminal);
                }
            }
        }
        return contact(level, pos, run.loosened(end).joined(end), side) != Contact.NONE ? end : null;
    }

    /** Blocks without a block entity that wires lead to. */
    static boolean takesWires(BlockState state) {
        return state.getBlock() instanceof KnifeSwitchBlock || state.getBlock() instanceof ContactorRelayBlock
            || state.getBlock() instanceof CopperBusbarBlock || state.getBlock() instanceof GroundRodBlock
            || state.getBlock() instanceof CableBlock;
    }

    /** Keeps the wire off the terminals around it that the player did not lead it to. */
    static void leaveAlone(ServerLevel level, BlockPos pos, WireRun laid) {
        WiringBlockEntity wiring = at(level, pos);
        WireRun run = wiring != null ? wiring.run(laid.face(), laid.lane()) : null;
        if (run != null) {
            for (Direction side : Direction.values()) {
                wiring.setCut(run, side, run.endOnBlock(side) == null);
            }
        }
    }

    private static Contact contact(BlockGetter level, BlockPos pos, WireRun run, Direction side) {
        BlockPos target = pos.relative(side);
        if (side == run.face().getOpposite()) {
            return Contact.NONE;
        }
        BlockEntity entity = level.getBlockEntity(target);
        if (Earthing.isEarth(run) && (GridDevices.of(entity) != null && !(entity instanceof WireHost)
            || level.getBlockState(target).getBlock() instanceof GroundRodBlock)) {
            return Contact.MATCH;
        }
        if (entity instanceof WireHost fixture) {
            Direction from = side.getOpposite();
            WireEnd end = run.endOnBlock(side);
            WireColor core = end != null && end.to() >= 0 && !run.isCable() ? WireColor.values()[end.to()] : run.cores().getFirst();
            return fixture.fixtureFace() == run.face()
                && (run.isCable() ? fixture.cableContact(from, EnumSet.of(from), core) : fixture.contact(from, EnumSet.of(from), core)) >= 0 ? Contact.MATCH : Contact.NONE;
        }
        KernelAttachedBlock device = GridDevices.of(entity);
        if (device != null) {
            int terminal = run.isCable() ? Arrays.asList(device.getTerminalPositions()).indexOf(pos)
                : Terminals.forRun(device, pos, run);
            TerminalRole role = terminal >= 0 ? device.getTerminalRoles()[terminal] : TerminalRole.ENERGY;
            if (role == TerminalRole.ENERGY || run.isCable() && !(run.isMains() ? role.isAc() : role.isDc())) {
                return Contact.NONE;
            }
            return run.isCable() || run.color().fits(role) ? Contact.MATCH : Contact.BY_HAND;
        }
        Block block = level.getBlockState(target).getBlock();
        if (block instanceof KnifeSwitchBlock || block instanceof ContactorRelayBlock) {
            return Contact.MATCH;
        }
        if (run.isCable()) {
            return Contact.NONE;
        }
        if (Earthing.isEarth(run)) {
            // Earths a minus busbar, or shorts a live one: the player has to mean it.
            return block instanceof CopperBusbarBlock || block instanceof CableBlock ? Contact.BY_HAND : Contact.NONE;
        }
        return block instanceof CopperBusbarBlock ? Contact.MATCH : block instanceof CableBlock ? Contact.BY_HAND : Contact.NONE;
    }

    /** Takes one wire away and leaves its neighbours with a loose end. */
    public static void remove(ServerLevel level, BlockPos pos, WireRun run, boolean drop) {
        WiringBlockEntity wiring = at(level, pos);
        if (wiring == null || !wiring.runs().contains(run)) {
            return;
        }
        wiring.remove(run);
        loosenPartners(level, pos, run);
        if (drop) {
            Block.popResource(level, pos, WireItem.stackOf(run));
        }
        if (wiring.runs().isEmpty()) {
            level.removeBlock(pos, false);
        }
    }

    static void loosenPartners(ServerLevel level, BlockPos pos, WireRun run) {
        run.ends().forEach(end -> loosenPartner(level, pos, run, end));
    }

    private static void loosenPartner(ServerLevel level, BlockPos pos, WireRun run, WireEnd end) {
        if (end.reach() == Reach.BLOCK) {
            return;
        }
        WireEnd.Partner partner = end.partner(pos, run.face());
        WiringBlockEntity host = level.isLoaded(partner.pos()) ? at(level, partner.pos()) : null;
        WireRun other = host != null ? host.run(partner.face(), run.laneAt(end)) : null;
        if (other != null && other.goesTo(partner.end())) {
            host.put(other.loosened(partner.end()));
        }
    }

    /** Something changed at {@code from}: wires fall off a missing wall, let go of a missing terminal and take a new one. */
    static void neighborChanged(ServerLevel level, BlockPos pos, BlockPos from) {
        WiringBlockEntity wiring = at(level, pos);
        if (wiring == null || !level.isLoaded(from)) {
            return;
        }
        EnumSet<Direction> changed = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (pos.relative(side).equals(from)) {
                changed.add(side);
            }
        }
        for (WireRun run : wiring.runs()) {
            if (changed.contains(run.face()) && !isHeld(level, pos, run.face())) {
                remove(level, pos, run, true);
                continue;
            }
            WireRun next = run;
            for (WireEnd end : run.ends()) {
                if (end.reach() == Reach.BLOCK && changed.contains(end.side()) && contact(level, pos, run, end.side()) == Contact.NONE) {
                    next = next.loosened(end);
                    if (end.to() >= 0) {
                        wiring.setCut(run, end.side(), true); // The player chose that screw; the next device may have others.
                    }
                }
            }
            EnumSet<Direction> open = changed.clone();
            open.removeIf(side -> wiring.isCut(run, side));
            next = joinTerminals(level, pos, next, open);
            if (!next.equals(run)) {
                wiring.put(next);
            }
        }
    }

    static void smoke(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
        VoltcraftSounds.play(level, pos, VoltcraftSounds.WIRE_BURN);
    }
}
