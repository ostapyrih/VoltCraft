package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.server.level.ServerLevel;
import java.util.LinkedHashSet;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The protective earth: yellow-green wires and the third core of mains cables and cords, from metal cases to
 * ground rods. It carries no current in normal use, so it is no part of the circuit and is only traced when asked.
 */
public final class Earthing {
    /** A wire, or with no face the case of the block at {@code pos}. */
    private record Node(BlockPos pos, @Nullable Direction face, int lane) {
        static Node of(BlockPos pos) {
            return new Node(pos.immutable(), null, -1);
        }

        static Node of(BlockPos pos, WireRun run) {
            return new Node(pos.immutable(), run.face(), run.lane());
        }
    }

    private Earthing() {
    }

    public static boolean isEarth(WireRun run) {
        return run.color() == WireColor.EARTH;
    }

    private static boolean hasEarthCore(WireRun run) {
        return run.isMains() || isEarth(run);
    }

    /** Whether water stands in or beside the block space at {@code pos}. */
    public static boolean touchesWater(BlockGetter level, BlockPos pos) {
        if (level.getFluidState(pos).is(FluidTags.WATER)) {
            return true;
        }
        for (Direction side : Direction.values()) {
            if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** Resistance from the case of the block at {@code pos} to earth through all rods it is joined to; infinite without one. */
    public static double ohms(GridManager grid, BlockGetter level, BlockPos pos) {
        return trace(grid, level, Node.of(pos));
    }

    /** The same for a wire; infinite for one without an earth core. */
    public static double ohms(GridManager grid, BlockGetter level, BlockPos pos, WireRun run) {
        return hasEarthCore(run) ? trace(grid, level, Node.of(pos, run)) : Double.POSITIVE_INFINITY;
    }

    /**
     * Leakage current in one earth wire. Cut there, the earth net falls into two parts, each with its own rods and
     * leaking devices; what the wire carries evens out their voltages. 0 in a ring, where the way is not known.
     */
    public static double leakAmps(ServerLevel world, BlockPos pos, WireRun run) {
        GridManager grid = GridManager.get(world);
        Node cut = Node.of(pos, run);
        Set<Node> ways = new LinkedHashSet<>();
        fromWire(grid, cut, ways);
        if (ways.size() != 2) {
            return 0.0;
        }
        double[] amps = new double[2];
        double[] siemens = new double[2];
        Set<Node> before = Set.of();
        int side = 0;
        for (Node way : ways) {
            Set<Node> seen = new HashSet<>(Set.of(cut));
            if (before.contains(way)) {
                return 0.0;
            }
            siemens[side] = 1.0 / trace(grid, world, way, seen);
            for (Node node : seen) {
                ShockHazard.CaseFault fault = node.face() == null ? ShockHazard.caseFault(world, node.pos()) : null;
                amps[side] += fault != null ? fault.leakAmps() : 0.0;
            }
            before = seen;
            side++;
        }
        double total = siemens[0] + siemens[1];
        return total > 0.0 ? Math.abs(amps[0] - (amps[0] + amps[1]) * siemens[0] / total) : 0.0;
    }

    private static double trace(GridManager grid, BlockGetter level, Node start) {
        return trace(grid, level, start, new HashSet<>());
    }

    /** @param seen where not to go; gets everything that was reached */
    private static double trace(GridManager grid, BlockGetter level, Node start, Set<Node> seen) {
        double siemens = 0.0;
        seen.add(start);
        ArrayDeque<Node> queue = new ArrayDeque<>(Set.of(start));
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            Set<Node> next = new HashSet<>();
            if (node.face() != null) {
                fromWire(grid, node, next);
            } else {
                BlockState state = level.getBlockState(node.pos());
                if (state.getBlock() instanceof GroundRodBlock) {
                    siemens += 1.0 / GroundRodBlock.ohms(level, node.pos(), state);
                }
                fromBlock(grid, level, node.pos(), next);
            }
            for (Node found : next) {
                if (seen.add(found)) {
                    queue.add(found);
                }
            }
        }
        return siemens > 0.0 ? 1.0 / siemens : Double.POSITIVE_INFINITY;
    }

    private static void fromWire(GridManager grid, Node node, Set<Node> out) {
        WireHost host = grid.wireHost(node.pos());
        WireRun run = host != null ? host.run(node.face(), node.lane()) : null;
        if (run == null) {
            return;
        }
        for (WireEnd end : run.ends()) {
            if (end.reach() == WireEnd.Reach.BLOCK) {
                BlockPos target = node.pos().relative(end.side());
                if (takes(grid, target, run)) {
                    out.add(Node.of(target));
                }
                continue;
            }
            WireEnd.Partner partner = end.partner(node.pos(), run.face());
            WireHost other = grid.wireHost(partner.pos());
            WireRun joined = other != null ? other.run(partner.face(), run.lane()) : null;
            if (joined != null && joined.goesTo(partner.end())) {
                out.add(Node.of(partner.pos(), joined));
            }
        }
    }

    /** A fixture only takes wires on its own wall. */
    private static boolean takes(GridManager grid, BlockPos block, WireRun run) {
        WireHost fixture = grid.wireHost(block);
        return fixture == null || fixture.fixtureFace() == run.face();
    }

    private static void fromBlock(GridManager grid, BlockGetter level, BlockPos pos, Set<Node> out) {
        for (Direction side : Direction.values()) {
            WireHost host = grid.wireHost(pos.relative(side));
            if (host == null) {
                continue;
            }
            for (WireRun run : host.runs()) {
                if (hasEarthCore(run) && run.goesTo(new WireEnd(side.getOpposite(), WireEnd.Reach.BLOCK)) && takes(grid, pos, run)) {
                    out.add(Node.of(host.getBlockPos(), run));
                }
            }
        }
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos));
        OutletHost outlets = grid.wireHost(pos) instanceof OutletHost own ? own : device != null ? device.outlets() : null;
        if (outlets != null) {
            for (OutletBank.Cord cord : outlets.outletBank().cords()) {
                out.add(Node.of(cord.device()));
            }
        }
        if (OutletBank.hasPlug(level, pos)) {
            OutletHost socket = grid.outletOf(pos);
            if (socket != null) {
                out.add(Node.of(socket.getBlockPos()));
            }
        }
    }
}
