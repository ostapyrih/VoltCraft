package com.ostapyrih.voltcraft.api.grid;

/**
 * What the 230 V to FE bridge does. Its input and the reason for a stop are in {@link ElectricalGrid#device}. Since 1.6.
 *
 * @param fePerTick FE given to machines in the last tick
 * @param maxFePerTick the most it can give without end; more comes out of its buffer for a while
 * @param lossWatts power that turns into heat
 */
public record EnergyBridgeReading(double fePerTick, double maxFePerTick, double lossWatts) {
}
