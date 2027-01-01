package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Server-side contract for a block entity whose electrical behavior is simulated
 * centrally by the kernel-owned island topology ({@code GridManager}).
 *
 * <p>Implemented by every production block entity that takes part in the simulation
 * (sources, storage, converters, creative blocks). Cables and passive switchgear are plain
 * grid nodes and do not implement it.</p>
 */
public interface KernelAttachedBlock extends RippleFilter {
    double[] SINGLE_PHASE = {0.0};
    double[] THREE_PHASE = {0.0, -2.0 * Math.PI / 3.0, 2.0 * Math.PI / 3.0};

    ElectricalElement getElement();

    BlockPos[] getTerminalPositions();

    /** What each of {@link #getTerminalPositions} is for, in the same order. */
    default TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.NEGATIVE, TerminalRole.POSITIVE};
    }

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

    /** Terminal behind which the wave of this series device has another shape; -1 for none. */
    default int cutTerminal() {
        return -1;
    }

    /** Shape behind {@link #cutTerminal} for a wave that has the shape {@code before} at its other side. */
    default Waveform cutShape(Waveform before) {
        return before;
    }

    /** Frequency an AC source runs at; ignored for DC sources. */
    default double outputFrequencyHz() {
        return GridConstants.AC_FREQUENCY_HZ;
    }

    /**
     * What is wrong with the device itself, for instruments. The wiring around it is not its concern.
     *
     * @param volts RMS voltage on its input or only terminal pair
     * @param frequencyHz frequency there; 0 for DC
     */
    default DeviceFault fault(double volts, double frequencyHz) {
        return DeviceFault.NONE;
    }

    /** What a thermal camera sees; NaN for a device whose temperature is not simulated. */
    default double getTemperatureCelsius() {
        return Double.NaN;
    }

    /** Whether its screws stand on the lid, above the sides the terminals are on. */
    default boolean hasScrewsOnLid() {
        return false;
    }

    /** Sockets in its front that plugs go into; null for most devices. */
    @Nullable
    default OutletHost outlets() {
        return null;
    }

    /** The plug whose pins its first terminals are, instead of screws on its sides; null without one. */
    @Nullable
    default PlugType plugType() {
        return null;
    }

    /** The power inlet in the world's directions, relative to the corner of the block. */
    record Inlet(Vec3 point, Direction side) {
    }

    /** Null when it is not said where the cord goes. */
    @Nullable
    default Inlet inlet() {
        return null;
    }

    /** Cords that fit its inlet; empty without one. */
    default java.util.Set<PlugType> cordTypes() {
        return java.util.Set.of();
    }

    default boolean hasPlug() {
        return plugType() != null;
    }

    /** Whether the pair of terminals starting at {@code first} is a protection that is open. */
    default boolean isPairOpen(int first) {
        return fault(0.0, 0.0) == DeviceFault.TRIPPED;
    }

    /** Whether it sits in one wire like a breaker, where no voltage across it is the healthy state. */
    default boolean isSeriesDevice() {
        return false;
    }

    /** Called on an AC source whose circuit holds a source of another frequency or phase; it must disconnect. */
    default void onFrequencyClash() {
    }

    /**
     * Phase angle of an AC source in radians, against the common zero of the grid. Only asked where
     * {@link #ownsPhase()} is false; all others get their angle from the grid when they start.
     */
    default double outputPhaseRadians() {
        return 0.0;
    }

    /** Whether the source starts at an angle of its own, or that of a live line; false when it copies its input or its line. */
    default boolean ownsPhase() {
        return isACSource();
    }

    /** Whether it joins two AC lines magnetically, terminals 0 and 1 with 2 and 3, and passes power either way. */
    default boolean isTransformer() {
        return false;
    }

    /** The neutral of an AC output that is tied to the case; -1 for none. */
    default int bondedTerminal() {
        TerminalRole[] roles = getTerminalRoles();
        for (int i = outputTerminal(); isACSource() && i < roles.length; i++) {
            if (roles[i].isReturn()) {
                return i;
            }
        }
        return -1;
    }

    /** Power an AC source could give on top of its present load. */
    default double headroomWatts() {
        return Double.POSITIVE_INFINITY;
    }

    /** Whether the source holds the voltage of its line; false for one that only pushes current into a live line. */
    default boolean isGridForming() {
        return true;
    }

    /** Index of the first output terminal; 0 for a device with one terminal pair. */
    default int outputTerminal() {
        return getTerminalPositions().length >= 4 ? 2 : 0;
    }

    /** Angle of each output against the first; three entries for a three-phase source with terminals L1, N, L2, N, L3, N. */
    default double[] outputPhaseOffsets() {
        return SINGLE_PHASE;
    }

    /** Power that inverters feeding the same line may take over from this source; negative when they feed too much. */
    default double spareLoadWatts() {
        return 0.0;
    }
}
