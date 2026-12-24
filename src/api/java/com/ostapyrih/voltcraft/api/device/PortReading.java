package com.ostapyrih.voltcraft.api.device;

import com.ostapyrih.voltcraft.api.electrical.Waveform;

/**
 * What one terminal pair carried in the last tick.
 *
 * @param volts RMS voltage; negative on a DC input with swapped wires
 * @param amps RMS current, never negative
 * @param watts power taken by an input or given by an output, never negative
 * @param frequencyHz 0 for DC
 * @param waveform shape of the voltage; {@link Waveform#distortion()} is what sensitive devices care about
 */
public record PortReading(double volts, double amps, double watts, double frequencyHz, Waveform waveform,
                          PortStatus status) {
    public static final PortReading NONE = new PortReading(0.0, 0.0, 0.0, 0.0, Waveform.DC, PortStatus.NO_POWER);

    public boolean isPowered() {
        return status.isPowered();
    }
}
