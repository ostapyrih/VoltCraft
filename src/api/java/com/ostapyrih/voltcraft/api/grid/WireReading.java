package com.ostapyrih.voltcraft.api.grid;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.electrical.Waveform;

/**
 * What a meter finds on a cable.
 *
 * @param volts RMS voltage to the farthest rail of the same circuit
 * @param amps RMS current through the cable
 * @param frequencyHz 0 for DC
 * @param fault why nothing flows, or {@link DeviceFault#NONE}
 */
public record WireReading(double volts, double amps, double temperatureC, double frequencyHz, Waveform waveform,
                          DeviceFault fault) {
}
