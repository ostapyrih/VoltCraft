package com.ostapyrih.voltcraft.api.grid;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;

/**
 * What a meter finds on one terminal pair of any device, VoltCraft's own included.
 *
 * @param watts power taken from the circuit; negative when the device gives power
 * @param frequencyHz 0 for DC
 */
public record DeviceReading(double volts, double amps, double watts, double frequencyHz, DeviceFault fault) {
}
