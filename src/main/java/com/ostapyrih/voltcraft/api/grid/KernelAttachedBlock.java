package com.ostapyrih.voltcraft.api.grid;

import com.ostapyrih.voltcraft.api.electrical.ElectricalElement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Server-side contract for a block entity whose electrical behavior is simulated
 * centrally by the kernel-owned island topology ({@code GridManager}).
 *
 * <p>Implemented by every production block entity that takes part in the simulation
 * (sources, storage, converters, creative blocks). Cables and passive switchgear are plain
 * grid nodes and do not implement it.</p>
 */
public interface KernelAttachedBlock {
    ElectricalElement getElement();

    BlockPos[] getTerminalPositions();

    double[] getStateArray();

    void setStateArray(double[] state);

    BlockPos getBlockPos();

    void tickElectrical(ServerLevel world);

    default boolean isActiveSource() {
        return false;
    }

    default boolean isACSource() {
        return false;
    }
}
