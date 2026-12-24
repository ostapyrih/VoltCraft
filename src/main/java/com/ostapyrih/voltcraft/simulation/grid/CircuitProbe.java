package com.ostapyrih.voltcraft.simulation.grid;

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
     * @param looseEnd terminal position with nothing attached, or null
     */
    public record PortReading(double volts, double amps, double watts, double frequencyHz, DeviceFault fault,
                              @Nullable BlockPos looseEnd) {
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

    /** Null where there is no cable, or before its circuit was solved for the first time. */
    @Nullable
    public static WireReading wire(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(pos);
        PointReading here = island != null ? island.reading(pos) : null;
        if (here == null) {
            return null;
        }
        double volts = 0.0;
        for (BlockPos other : island.nodeIndex().keySet()) {
            volts = Math.max(volts, here.voltsTo(island.reading(other)));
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
            terminals.length > 0 ? terminals[0] : null));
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
        if (own != DeviceFault.TRIPPED && own != DeviceFault.NOT_RUNNING && own != DeviceFault.EMPTY) {
            fault = loop(island, index, first);
            if (fault == DeviceFault.NONE) {
                boolean fed = block.isSeriesDevice() || block.isActiveSource()
                    || first > 0 && first >= block.outputTerminal() || volts >= DEAD_VOLTS;
                fault = fed ? own : DeviceFault.NO_VOLTAGE;
            }
        }
        return new PortReading(volts, current[first].magnitude(),
            across.re * current[first].re + across.im * current[first].im, hz, fault,
            fault == DeviceFault.NO_RETURN_PATH ? looseEnd(island, index, first) : null);
    }

    @Nullable
    private static BlockPos looseEnd(IslandContext island, int index, int first) {
        int[] own = island.terminalIndices().get(index);
        for (int k = first; k < first + 2; k++) {
            int node = own[k];
            boolean attached = island.conductors().stream().anyMatch(c -> c.nodeA() == node || c.nodeB() == node);
            for (int i = 0; i < island.blocks().size(); i++) {
                for (int terminal : island.terminalIndices().get(i)) {
                    attached |= i != index && terminal == node;
                }
            }
            if (!attached) {
                return island.nodePosition(node);
            }
        }
        return null;
    }

    /** Best verdict of all device ports that touch the cable net of {@code node}. */
    private static DeviceFault loopThroughWire(IslandContext island, int node) {
        boolean[] net = reach(island, node, -1, 0, false, false);
        DeviceFault verdict = DeviceFault.NO_RETURN_PATH;
        for (int i = 0; i < island.blocks().size(); i++) {
            int[] t = island.terminalIndices().get(i);
            for (int first = 0; first + 1 < t.length; first += 2) {
                if (net[t[first]] == net[t[first + 1]]) {
                    continue;
                }
                DeviceFault fault = isOpen(island.blocks().get(i)) ? DeviceFault.PROTECTION_OPEN : loop(island, i, first);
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

    static boolean isOpen(KernelAttachedBlock block) {
        return block.fault(0.0, 0.0) == DeviceFault.TRIPPED;
    }

    /** Nodes reached from {@code start} through cables and, if asked, through all device ports but the given one. */
    private static boolean[] reach(IslandContext island, int start, int index, int first,
                                   boolean throughDevices, boolean throughOpenProtection) {
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < island.nodeCount(); i++) {
            links.add(new ArrayList<>());
        }
        for (Conductor cable : island.conductors()) {
            link(links, cable.nodeA(), cable.nodeB());
        }
        for (int i = 0; throughDevices && i < island.blocks().size(); i++) {
            if (!throughOpenProtection && isOpen(island.blocks().get(i))) {
                continue;
            }
            int[] t = island.terminalIndices().get(i);
            for (int k = 0; k + 1 < t.length; k += 2) {
                if (i != index || k != first) {
                    link(links, t[k], t[k + 1]);
                }
            }
        }
        boolean[] reached = new boolean[island.nodeCount()];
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

    private static void link(List<List<Integer>> links, int a, int b) {
        links.get(a).add(b);
        links.get(b).add(a);
    }
}
