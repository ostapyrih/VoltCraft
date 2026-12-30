package com.ostapyrih.voltcraft.api.grid;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Reads circuits the way the multimeter does, for monitors, computers and automation. Nothing here
 * changes a circuit. A reading walks the whole circuit, so take it when needed or a few times a second.
 */
public final class ElectricalGrid {
    private ElectricalGrid() {
    }

    /** Empty where there is no cable, or before its circuit was calculated for the first time. */
    public static Optional<WireReading> wire(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().wire(level, pos);
    }

    /** RMS voltage between two cables; empty when either is no cable, 0 between separate circuits. */
    public static OptionalDouble voltsBetween(ServerLevel level, BlockPos a, BlockPos b) {
        return VoltcraftApi.provider().voltsBetween(level, a, b);
    }

    /** The input or only terminal pair first, then the output; one entry per line of a three-phase port. Empty when no device is there. */
    public static List<DeviceReading> device(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().device(level, pos);
    }

    /** Charge from 0 to 1 of a battery block or rack; empty for anything else. */
    public static OptionalDouble stateOfCharge(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().stateOfCharge(level, pos);
    }

    /** Degrees Celsius of a device or cable; empty where there is none, or its temperature is not known. Since 1.4. */
    public static OptionalDouble temperature(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().temperature(level, pos);
    }

    /**
     * Position of a contactor, knife switch, wall switch, breaker, residual-current breaker or fuse box, and of the
     * main breaker of a distribution panel; empty for anything else. Cheap. Since 1.6.
     */
    public static Optional<SwitchState> switchState(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().switchState(level, pos);
    }

    /** Empty where there is no household energy meter. Cheap. Since 1.6. */
    public static Optional<EnergyMeterReading> energyMeter(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().energyMeter(level, pos);
    }

    /** Of the bridge from 230 V to FE or back; empty for anything else. Cheap. Since 1.6. */
    public static Optional<EnergyBridgeReading> energyBridge(ServerLevel level, BlockPos pos) {
        return VoltcraftApi.provider().energyBridge(level, pos);
    }
}
