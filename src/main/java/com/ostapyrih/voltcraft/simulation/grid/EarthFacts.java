package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/**
 * What the world adds to the earth network and no wire tells: a change in it rebuilds the network.
 *
 * @param rods resistance to soil of every ground rod a wire leads to, in ohms; short ones are left out
 * @param leaks wet devices and the terminal whose insulation the water bridges; for a box, switch or socket its node
 * @param bonds AC sources, whose frame is joined to their neutral, and that terminal
 * @param switches switchgear without a block entity: an earth wire goes to its case, not to its contacts
 */
record EarthFacts(Map<BlockPos, Double> rods, Map<BlockPos, Integer> leaks, Map<BlockPos, Integer> bonds, Set<BlockPos> switches) {
    static final EarthFacts NONE = new EarthFacts(Map.of(), Map.of(), Map.of(), Set.of());
    /** Another terminal takes over the leak only when its voltage is clearly higher, so that two do not alternate. */
    private static final double CLEARLY_HIGHER = 1.5;

    static EarthFacts look(ServerLevel world, GridManager grid, Collection<KernelAttachedBlock> blocks,
                           Collection<WireHost> hosts, EarthFacts before) {
        Map<BlockPos, Double> rods = new HashMap<>();
        Set<BlockPos> switches = new HashSet<>();
        for (WireHost host : hosts) {
            for (WireRun run : host.runs()) {
                if (!Earthing.hasEarthCore(run)) {
                    continue;
                }
                for (WireEnd end : run.ends()) {
                    BlockPos target = host.getBlockPos().relative(end.side());
                    if (end.reach() != WireEnd.Reach.BLOCK || !world.isLoaded(target)) {
                        continue;
                    }
                    Block block = world.getBlockState(target).getBlock();
                    if (block instanceof GroundRodBlock) {
                        double ohms = GroundRodBlock.ohms(world, target, world.getBlockState(target));
                        if (ohms < Double.POSITIVE_INFINITY) {
                            rods.put(target, ohms);
                        }
                    } else if (block instanceof KnifeSwitchBlock || block instanceof ContactorRelayBlock) {
                        switches.add(target);
                    }
                }
            }
        }
        Map<BlockPos, Integer> leaks = new HashMap<>();
        Map<BlockPos, Integer> bonds = new HashMap<>();
        for (KernelAttachedBlock block : blocks) {
            BlockPos pos = block.getBlockPos();
            TerminalRole[] roles = block.getTerminalRoles();
            // The output of a power station floats, as that of a real one.
            if (block.isACSource() && !WireNodes.isVirtual(pos)) {
                for (int i = block.outputTerminal(); i < roles.length; i++) {
                    if (roles[i].isReturn()) {
                        bonds.put(pos.immutable(), i);
                        break;
                    }
                }
            }
            boolean doubleInsulated = block.plugType() != null && !block.plugType().isEarthed();
            if (!doubleInsulated && world.isLoaded(pos) && Earthing.touchesWater(world, pos)) {
                int terminal = leakingTerminal(grid, block, roles, before.leaks.get(pos));
                if (terminal >= 0) {
                    leaks.put(pos.immutable(), terminal);
                }
            }
        }
        for (WireHost host : hosts) {
            BlockPos pos = host.getBlockPos();
            if (!(host instanceof KernelAttachedBlock) && world.isLoaded(pos) && world.getBlockState(pos).getBlock() instanceof FixtureBlock fixture
                && !fixture.isSealed() && Earthing.touchesWater(world, pos)) {
                int node = leakingNode(grid, pos, before.leaks.get(pos));
                if (node >= 0) {
                    leaks.put(pos.immutable(), node);
                }
            }
        }
        return new EarthFacts(rods, leaks, bonds, switches);
    }

    /** The same for a box, a switch or a socket, which has only nodes; -1 while no wire is in it. */
    private static int leakingNode(GridManager grid, BlockPos pos, Integer before) {
        int best = -1;
        double highest = 0.0;
        for (int i = 0; i < WireNodes.HOST_NODES; i++) {
            BlockPos node = WireNodes.host(pos, i);
            IslandContext island = grid.getIslandAt(node);
            if (island == null) {
                continue;
            }
            double volts = island.voltsToSoil(island.nodeIndex().get(node));
            volts = Double.isNaN(volts) ? 0.0 : before != null && before == i ? volts * CLEARLY_HIGHER : volts;
            if (best < 0 || volts > highest || volts == highest && before != null && before == i) {
                best = i;
                highest = volts;
            }
        }
        return best;
    }

    private static int leakingTerminal(GridManager grid, KernelAttachedBlock block, TerminalRole[] roles, Integer before) {
        IslandContext island = grid.getIslandOf(block);
        int[] nodes = island != null ? island.terminalIndices().get(island.elementIndex().get(block.getBlockPos())) : null;
        int best = -1;
        double highest = 0.0;
        for (int i = 0; i < roles.length; i++) {
            if (roles[i].isReturn() || roles[i] == TerminalRole.ENERGY) {
                continue;
            }
            double volts = nodes != null && i < nodes.length ? island.voltsToSoil(nodes[i]) : Double.NaN;
            volts = Double.isNaN(volts) ? 0.0 : before != null && before == i ? volts * CLEARLY_HIGHER : volts;
            if (best < 0 || volts > highest || volts == highest && before != null && before == i) {
                best = i;
                highest = volts;
            }
        }
        return best;
    }
}
