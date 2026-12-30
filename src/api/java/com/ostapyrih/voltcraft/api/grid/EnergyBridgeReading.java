package com.ostapyrih.voltcraft.api.grid;

/**
 * What an energy bridge does. Its 230 V side and the reason for a stop are in {@link ElectricalGrid#device}. Since 1.6.
 *
 * @param toGrid false for the bridge from 230 V to FE, true for the one from FE to 230 V
 * @param fePerTick FE given to machines, or taken for the grid, in the last tick
 * @param maxFePerTick the most it converts without end; the buffer gives or takes more for a while
 * @param lossWatts power that turns into heat
 */
public record EnergyBridgeReading(boolean toGrid, double fePerTick, double maxFePerTick, double lossWatts) {
}
