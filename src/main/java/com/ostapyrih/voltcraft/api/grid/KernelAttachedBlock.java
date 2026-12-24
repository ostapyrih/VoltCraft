package com.ostapyrih.voltcraft.api.grid;

import com.ostapyrih.voltcraft.api.electrical.GridConstants;
import com.ostapyrih.voltcraft.api.electrical.ElectricalElement;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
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

    /** Shape of the voltage an AC source puts out; ignored for DC sources. */
    default Waveform outputWaveform() {
        return Waveform.SINE;
    }

    /** Frequency an AC source runs at; ignored for DC sources. */
    default double outputFrequencyHz() {
        return GridConstants.AC_FREQUENCY_HZ;
    }

    /** Called on an AC source whose circuit holds a source of another frequency; it must disconnect. */
    default void onFrequencyClash() {
    }

    /** Phase angle of an AC source in radians, against the common zero of the grid. */
    default double outputPhaseRadians() {
        return 0.0;
    }
}
