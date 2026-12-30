package com.ostapyrih.voltcraft.api.grid;

/**
 * What a household energy meter shows. Since 1.6.
 *
 * @param wattHours energy that went to the house since the meter was made, at {@link com.ostapyrih.voltcraft.api.VoltcraftApi#TIME_SCALE};
 *                  it never goes back
 * @param watts active power to the house; negative while the house feeds the supply, which is not counted
 * @param volts RMS voltage between live and neutral
 * @param amps RMS current to the house
 */
public record EnergyMeterReading(double wattHours, double watts, double volts, double amps) {
}
