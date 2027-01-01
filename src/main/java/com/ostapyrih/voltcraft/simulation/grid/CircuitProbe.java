package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import com.ostapyrih.voltcraft.block.wiring.LightSwitchBlock;
import com.ostapyrih.voltcraft.block.switchgear.ContactorRelayBlock;
import com.ostapyrih.voltcraft.block.switchgear.KnifeSwitchBlock;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.BlockGetter;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Reads a circuit the way a multimeter does, and tells why nothing flows. Works only when asked. */
public final class CircuitProbe {
    private static final double DEAD_VOLTS = 0.5;

    /**
     * One pair of terminals of a device.
     *
     * @param watts power taken from the circuit; negative when the device gives power
     * @param looseEnd index of the terminal with nothing attached, or -1
     */
    public record PortReading(double volts, double amps, double watts, double frequencyHz, DeviceFault fault,
                              int looseEnd) {
    }

    /**
     * A cable or terminal.
     *
     * @param volts to the farthest rail of the same circuit
     */
    public record WireReading(double volts, PointReading point, DeviceFault fault) {
    }

    private CircuitProbe() {
    }

    /**
     * Where the probes of a meter go.
     *
     * @param other the second probe where both wires are at hand, as in a mains cable or a socket
     */
    public record Probe(BlockPos node, @Nullable BlockPos other) {
    }

    /** Null where there is nothing to measure at {@code pos}. */
    @Nullable
    public static Probe probe(GridManager grid, BlockGetter world, BlockPos pos, @Nullable Vec3 hit) {
        if (!(world.getBlockEntity(pos) instanceof WireHost host)) {
            return new Probe(pos.immutable(), null);
        }
        BlockPos[] nodes = host.probeNodes(hit);
        if (nodes == null) {
            return null;
        }
        for (int i = 0; i + 1 < nodes.length; i += 2) {
            if (grid.getIslandAt(nodes[i]) != null && grid.getIslandAt(nodes[i]) == grid.getIslandAt(nodes[i + 1])) {
                return new Probe(nodes[i], nodes[i + 1]);
            }
        }
        for (BlockPos node : nodes) {
            if (grid.getIslandAt(node) != null) {
                return new Probe(node, null);
            }
        }
        return null;
    }

    @Nullable
    public static WireReading wire(GridManager grid, @Nullable Probe probe) {
        WireReading wire = probe != null ? wire(grid, probe.node()) : null;
        PointReading other = probe != null && probe.other() != null ? grid.readingAt(probe.other()) : null;
        if (wire == null || other == null) {
            return wire;
        }
        double volts = wire.point().voltsTo(other);
        return new WireReading(volts, wire.point(), wire.fault() == DeviceFault.NONE && volts < DEAD_VOLTS
            ? DeviceFault.NO_VOLTAGE : wire.fault());
    }

    /** Null where there is no cable, or before its circuit was solved for the first time. */
    @Nullable
    public static WireReading wire(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(pos);
        PointReading here = island != null ? island.reading(pos) : null;
        if (here == null) {
            return null;
        }
        double volts = 0.0;
        int node = island.nodeIndex().get(pos);
        for (var other : island.nodeIndex().entrySet()) {
            if (island.isSameCircuit(node, other.getValue())) {
                volts = Math.max(volts, here.voltsTo(island.reading(other.getKey())));
            }
        }
        DeviceFault fault = loopThroughWire(island, island.nodeIndex().get(pos));
        return new WireReading(volts, here, fault != DeviceFault.NONE || volts >= DEAD_VOLTS ? fault : DeviceFault.NO_VOLTAGE);
    }

    /** The input (or only) terminal pair first, then the output pair of a converter; three pairs for a three-phase port. */
    public static List<PortReading> device(GridManager grid, KernelAttachedBlock block) {
        BlockPos pos = block.getBlockPos();
        for (IslandContext island : grid.getIslands()) {
            Integer index = island.elementIndex().get(pos);
            if (index != null && island.kernel().getLastSolution() != null) {
                List<PortReading> ports = new ArrayList<>();
                for (int t = 0; t + 1 < island.terminalIndices().get(index).length; t += 2) {
                    ports.add(port(island, index, t));
                }
                return ports;
            }
        }
        BlockPos[] terminals = block.getTerminalPositions();
        return List.of(new PortReading(0.0, 0.0, 0.0, 0.0, DeviceFault.NO_RETURN_PATH,
            terminals.length > 0 ? 0 : -1));
    }

    /** An open knife switch, contactor or wall switch at the end of what {@code node} is joined to; null without one. */
    @Nullable
    public static BlockPos openSwitch(GridManager grid, BlockGetter world, BlockPos node) {
        IslandContext island = grid.getIslandAt(node);
        if (island == null) {
            return openSwitchAt(world, node);
        }
        boolean[] net = reach(island, island.nodeIndex().get(node), -1, 0, true, false);
        for (int i = 0; i < net.length; i++) {
            BlockPos found = net[i] ? openSwitchAt(world, island.nodePosition(i)) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos openSwitchAt(BlockGetter world, BlockPos node) {
        BlockPos pos = WireNodes.real(node);
        if (isOpenSwitch(world.getBlockState(pos))) {
            return pos;
        }
        if (world.getBlockEntity(pos) instanceof WireHost host) {
            for (WireRun run : host.runs()) {
                boolean here = run.cores().stream().anyMatch(core -> WireNodes.run(pos, run, core).equals(node));
                for (WireEnd end : here ? run.ends() : List.<WireEnd>of()) {
                    if (end.reach() == WireEnd.Reach.BLOCK && isOpenSwitch(world.getBlockState(pos.relative(end.side())))) {
                        return pos.relative(end.side());
                    }
                }
            }
        } else if (world.getBlockState(pos).getBlock() instanceof AbstractGridBlock) {
            for (Direction side : Direction.values()) {
                if (isOpenSwitch(world.getBlockState(pos.relative(side)))) {
                    return pos.relative(side);
                }
            }
        }
        return null;
    }

    private static boolean isOpenSwitch(BlockState state) {
        return switch (state.getBlock()) {
            case KnifeSwitchBlock knife -> state.getValue(KnifeSwitchBlock.OPEN);
            case ContactorRelayBlock contactor -> !state.getValue(ContactorRelayBlock.CLOSED);
            case LightSwitchBlock wall -> !state.getValue(LightSwitchBlock.ON);
            default -> false;
        };
    }

    private static PortReading port(IslandContext island, int index, int first) {
        KernelAttachedBlock block = island.blocks().get(index);
        int[] t = island.terminalIndices().get(index);
        Complex[] solution = island.kernel().getLastSolution();
        Complex[] current = island.kernel().terminalCurrents(index);
        Complex across = solution[t[first]].sub(solution[t[first + 1]]);
        double volts = across.magnitude();
        double hz = island.reading(island.nodePosition(t[first])).frequencyHz();
        DeviceFault own = first == 0 ? block.fault(volts, hz) : DeviceFault.NONE;
        DeviceFault fault = own;
        if (own != DeviceFault.TRIPPED && own != DeviceFault.NOT_RUNNING && own != DeviceFault.EMPTY
            && own != DeviceFault.SHORT_CIRCUIT) {
            fault = loop(island, index, first);
            if (fault == DeviceFault.NONE) {
                boolean fed = block.isSeriesDevice() || block.isActiveSource()
                    || first > 0 && first >= block.outputTerminal() || volts >= DEAD_VOLTS;
                fault = fed ? own : DeviceFault.NO_VOLTAGE;
            }
        }
        return new PortReading(volts, current[first].magnitude(),
            across.re * current[first].re + across.im * current[first].im, hz, fault,
            fault == DeviceFault.NO_RETURN_PATH ? looseEnd(island, index, first) : -1);
    }

    private static int looseEnd(IslandContext island, int index, int first) {
        int[] own = island.terminalIndices().get(index);
        for (int k = first; k < first + 2; k++) {
            int node = own[k];
            boolean attached = island.circuitConductors().stream().anyMatch(c -> c.nodeA() == node || c.nodeB() == node);
            for (int i = 0; i < island.blocks().size(); i++) {
                for (int terminal : island.terminalIndices().get(i)) {
                    attached |= i != index && terminal == node;
                }
            }
            if (!attached) {
                return k;
            }
        }
        return -1;
    }

    /** Best verdict of all device ports that touch the cable net of {@code node}. */
    private static DeviceFault loopThroughWire(IslandContext island, int node) {
        boolean[] net = reach(island, node, -1, 0, false, false);
        DeviceFault verdict = DeviceFault.NO_RETURN_PATH;
        for (int i = 0; i < island.blocks().size(); i++) {
            int[] t = island.terminalIndices().get(i);
            for (int first = 0; first + 1 < t.length; first += 2) {
                if (net[t[first]] && net[t[first + 1]] && !island.blocks().get(i).isSeriesDevice()) {
                    return DeviceFault.SHORT_CIRCUIT;
                }
                if (net[t[first]] == net[t[first + 1]]) {
                    continue;
                }
                DeviceFault fault = island.blocks().get(i).isPairOpen(first) ? DeviceFault.PROTECTION_OPEN : loop(island, i, first);
                if (fault == DeviceFault.NONE) {
                    return fault;
                }
                if (fault == DeviceFault.PROTECTION_OPEN) {
                    verdict = fault;
                }
            }
        }
        return verdict;
    }

    private static DeviceFault loop(IslandContext island, int index, int first) {
        int[] t = island.terminalIndices().get(index);
        if (reach(island, t[first], index, first, true, false)[t[first + 1]]) {
            return DeviceFault.NONE;
        }
        return reach(island, t[first], index, first, true, true)[t[first + 1]]
            ? DeviceFault.PROTECTION_OPEN : DeviceFault.NO_RETURN_PATH;
    }

    /** Nodes reached from {@code start} through cables and, if asked, through all device ports but the given one. */
    private static boolean[] reach(IslandContext island, int start, int index, int first,
                                   boolean throughDevices, boolean throughOpenProtection) {
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < island.nodeCount(); i++) {
            links.add(new ArrayList<>());
        }
        for (Conductor cable : island.circuitConductors()) {
            link(links, cable.nodeA(), cable.nodeB());
        }
        for (int i = 0; throughDevices && i < island.blocks().size(); i++) {
            int[] t = island.terminalIndices().get(i);
            for (int k = 0; k + 1 < t.length; k += 2) {
                if ((i != index || k != first) && (throughOpenProtection || !island.blocks().get(i).isPairOpen(k))) {
                    link(links, t[k], t[k + 1]);
                }
            }
        }
        return spread(links, start);
    }

    /** Nodes joined to {@code start} by wires and closed contacts, but not through the device at {@code index} or any load. */
    static boolean[] lineBehind(IslandContext island, int start, int index) {
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < island.nodeCount(); i++) {
            links.add(new ArrayList<>());
        }
        island.circuitConductors().forEach(cable -> link(links, cable.nodeA(), cable.nodeB()));
        for (int i = 0; i < island.blocks().size(); i++) {
            int[] t = island.terminalIndices().get(i);
            for (int k = 0; i != index && island.blocks().get(i).isSeriesDevice() && k + 1 < t.length; k += 2) {
                if (!island.blocks().get(i).isPairOpen(k)) {
                    link(links, t[k], t[k + 1]);
                }
            }
        }
        return spread(links, start);
    }

    private static boolean[] spread(List<List<Integer>> links, int start) {
        boolean[] reached = new boolean[links.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        reached[start] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            for (int next : links.get(queue.poll())) {
                if (!reached[next]) {
                    reached[next] = true;
                    queue.add(next);
                }
            }
        }
        return reached;
    }

    static void link(List<List<Integer>> links, int a, int b) {
        links.get(a).add(b);
        links.get(b).add(a);
    }
}
