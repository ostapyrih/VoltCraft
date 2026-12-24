package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One terminal of a device and the terminal pair it belongs to. */
public record DeviceTerminal(TerminalRole role, Port port) {
    public enum Port { ONLY, INPUT, OUTPUT }

    /** Terminal on the hit side; on the lid or the base, the one at the nearest edge. */
    @Nullable
    public static DeviceTerminal at(@Nullable KernelAttachedBlock device, Direction side, Vec3 hit) {
        if (device == null) {
            return null;
        }
        DeviceTerminal terminal = on(device, side);
        if (terminal == null && side.getAxis().isVertical()) {
            Vec3 offset = hit.subtract(Vec3.atCenterOf(device.getBlockPos()));
            if (Math.max(Math.abs(offset.x), Math.abs(offset.z)) > 0.15) {
                terminal = on(device, Direction.getNearest(offset.x, 0.0, offset.z));
            }
        }
        return terminal;
    }

    @Nullable
    private static DeviceTerminal on(KernelAttachedBlock device, Direction side) {
        BlockPos[] terminals = device.getTerminalPositions();
        TerminalRole[] roles = device.getTerminalRoles();
        for (int i = 0; i < terminals.length; i++) {
            if (device.getBlockPos().relative(side).equals(terminals[i])) {
                return new DeviceTerminal(roles[i], device.outputTerminal() == 0 || device.outputTerminal() >= terminals.length
                    ? Port.ONLY : i < device.outputTerminal() ? Port.INPUT : Port.OUTPUT);
            }
        }
        return null;
    }
}
