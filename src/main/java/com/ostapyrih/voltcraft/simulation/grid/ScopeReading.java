package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What an oscilloscope sees: voltage with its angle, and current.
 *
 * @param volts one entry, or three for a three-phase port
 * @param amps the current that belongs to the first voltage
 * @param temperatureC of the wire or device; NaN when it is not known
 */
public record ScopeReading(List<Complex> volts, Complex amps, double frequencyHz, Waveform waveform, double temperatureC) {
    /** Angle by which the current lags the voltage, in radians, between -90 and 90 degrees. */
    public double lag() {
        if (frequencyHz <= 0.0 || amps.magnitude() < 1.0e-3 || volts.getFirst().magnitude() < 0.1) {
            return 0.0;
        }
        double angle = volts.getFirst().mul(amps.conj()).phase();
        // Which way the current is counted depends on where the clamp points.
        return angle > Math.PI / 2.0 ? angle - Math.PI : angle < -Math.PI / 2.0 ? angle + Math.PI : angle;
    }

    /** Null where there is no circuit. On a converter {@code side} picks its input or output. */
    @Nullable
    public static ScopeReading at(GridManager grid, BlockGetter world, BlockPos pos, @Nullable Vec3 hit, Direction side) {
        KernelAttachedBlock device = world.getBlockEntity(pos) instanceof com.ostapyrih.voltcraft.simulation.wire.WireHost
            ? null : GridDevices.of(world.getBlockEntity(pos));
        return device != null ? device(grid, device, side) : wire(grid, CircuitProbe.probe(grid, world, pos, hit));
    }

    @Nullable
    private static ScopeReading device(GridManager grid, KernelAttachedBlock device, Direction side) {
        for (IslandContext island : grid.getIslands()) {
            Integer index = island.elementIndex().get(device.getBlockPos());
            Complex[] solution = island.kernel().getLastSolution();
            if (index == null || solution == null) {
                continue;
            }
            int[] t = island.terminalIndices().get(index);
            int split = device.outputTerminal();
            BlockPos clicked = device.getBlockPos().relative(side);
            boolean input = split >= t.length;
            for (int i = 0; i < split; i++) {
                input |= device.getTerminalPositions()[i].equals(clicked);
            }
            int first = input ? 0 : split;
            int end = input ? split : t.length;
            List<Complex> volts = new ArrayList<>();
            for (int i = first; i + 1 < end && volts.size() < 3; i += 2) {
                volts.add(solution[t[i]].sub(solution[t[i + 1]]));
            }
            var point = island.reading(island.nodePosition(t[first]));
            return point == null || volts.isEmpty() ? null : new ScopeReading(volts,
                island.kernel().terminalCurrents(index)[first], point.frequencyHz(), point.waveform(),
                device.getTemperatureCelsius());
        }
        return null;
    }

    /** Against the second wire of a mains cable, or the farthest rail of the circuit. */
    @Nullable
    private static ScopeReading wire(GridManager grid, @Nullable CircuitProbe.Probe probe) {
        IslandContext island = probe != null ? grid.getIslandAt(probe.node()) : null;
        var here = island != null ? island.reading(probe.node()) : null;
        if (here == null) {
            return null;
        }
        Complex best = Complex.ZERO;
        for (BlockPos other : probe.other() != null ? List.of(probe.other()) : island.nodeIndex().keySet()) {
            if (probe.other() == null && !island.isSameCircuit(island.nodeIndex().get(probe.node()), island.nodeIndex().get(other))) {
                continue;
            }
            var point = island.reading(other);
            if (point != null && here.voltsTo(point) > best.magnitude()) {
                best = here.voltage().sub(point.voltage());
            }
        }
        return new ScopeReading(List.of(best), island.busiestCurrent(probe.node()), here.frequencyHz(), here.waveform(),
            here.temperatureC());
    }
}
