package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One terminal of a device and the terminal pair it belongs to. */
public record DeviceTerminal(TerminalRole role, Port port) {
    public enum Port { ONLY, INPUT, OUTPUT, HIGH, LOW }

    /** Terminal on the hit side, the nearest one where there are several; on the lid or the base, at the nearest edge. */
    @Nullable
    public static DeviceTerminal at(@Nullable KernelAttachedBlock device, Direction side, Vec3 hit) {
        if (device == null) {
            return null;
        }
        DeviceTerminal terminal = on(device, side, hit);
        if (terminal == null && side.getAxis().isVertical()) {
            Vec3 offset = hit.subtract(Vec3.atCenterOf(device.getBlockPos()));
            if (Math.max(Math.abs(offset.x), Math.abs(offset.z)) > 0.15) {
                terminal = on(device, Direction.getNearest(offset.x, 0.0, offset.z), hit);
            }
        }
        return terminal;
    }

    @Nullable
    private static DeviceTerminal on(KernelAttachedBlock device, Direction side, Vec3 hit) {
        int i = Terminals.nearest(device, side, hit);
        if (i < 0) {
            return null;
        }
        if (device.isTransformer()) {
            return new DeviceTerminal(device.getTerminalRoles()[i], i < 2 ? Port.HIGH : Port.LOW);
        }
        int output = device.outputTerminal();
        return new DeviceTerminal(device.getTerminalRoles()[i], output == 0 || output >= device.getTerminalPositions().length
            ? Port.ONLY : i < output ? Port.INPUT : Port.OUTPUT);
    }
}
