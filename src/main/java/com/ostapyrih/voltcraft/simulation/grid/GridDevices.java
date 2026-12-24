package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.ElectricalDeviceHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** Finds electrical devices, VoltCraft's own and those other mods add through the API. */
public final class GridDevices {
    private GridDevices() {
    }

    @Nullable
    public static KernelAttachedBlock of(@Nullable BlockEntity entity) {
        if (entity instanceof KernelAttachedBlock own) {
            return own;
        }
        if (entity == null) {
            return null;
        }
        ElectricalDevice device = entity instanceof ElectricalDeviceHost host ? host.getElectricalDevice()
            : entity.getLevel() != null ? entity.getLevel().getCapability(VoltcraftApi.DEVICE, entity.getBlockPos(),
                entity.getBlockState(), entity, null) : null;
        return device instanceof KernelAttachedBlock foreign ? foreign : null;
    }

    /** Whether a whole-block conductor on {@code side} of the device at {@code pos} meets one terminal, and one only. */
    public static boolean hasTerminal(BlockGetter world, BlockPos pos, Direction side) {
        KernelAttachedBlock device = of(world.getBlockEntity(pos));
        if (device == null) {
            return false;
        }
        BlockPos[] terminals = device.getTerminalPositions();
        int first = Arrays.asList(terminals).indexOf(pos.relative(side));
        return first >= 0 && !Terminals.isShared(terminals, device.getTerminalRoles(), first);
    }
}
