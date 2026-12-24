package com.ostapyrih.voltcraft.simulation.core;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import net.minecraft.core.BlockPos;

/**
 * What an instrument finds at one point of a circuit. Everything that needs a live value from
 * the grid (shocks, burns, meters) reads it through this, never from the solver's own nodes.
 *
 * @param voltage RMS phasor against the 0 V reference of its circuit; subtract two readings
 *        of the same circuit to get the voltage between them
 * @param currentAmps RMS current through the busiest cable link at the point
 * @param temperatureC temperature of the hottest cable link at the point
 * @param frequencyHz frequency of the network; 0 for DC
 * @param waveform shape of the voltage
 * @param circuit lowest node of the circuit; between different circuits there is no voltage to measure
 */
public record PointReading(Complex voltage, double currentAmps, double temperatureC, double frequencyHz,
                           Waveform waveform, BlockPos circuit) {
    /** RMS voltage between two points; 0 when nothing joins them, as on a real meter. */
    public double voltsTo(PointReading other) {
        return other == null || !other.circuit.equals(circuit) ? 0.0 : voltage.sub(other.voltage).magnitude();
    }
}
