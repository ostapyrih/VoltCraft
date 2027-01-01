package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * One port of a block that has more of them than a device of the API: a USB port, a socket or a solar input of a
 * power station. The grid sees it as a device at a place that does not exist in the world.
 */
public final class SupplyPart implements KernelAttachedBlock {
    /** Beyond the places of adapters that players put into outlets. */
    private static final int FIRST_PLACE = 20;
    private static final int RETRY_TICKS = 40;
    /** A motor may start; what stays above the limit is an overload. */
    private static final int OVERLOAD_TICKS = 40;
    private static final double[] NO_STATE = {};

    private final BlockPos place;
    private final BlockPos[] pins;
    @Nullable
    private final InputSpec input;
    @Nullable
    private final OutputSpec output;
    private final DeviceElement element;
    private int shortTicks;
    private int overloadTicks;
    private int offTicks;
    private boolean tripped;

    private SupplyPart(BlockPos owner, int index, @Nullable InputSpec input, @Nullable OutputSpec output) {
        this.place = WireNodes.adapter(owner, FIRST_PLACE + index);
        this.pins = new BlockPos[]{pin(owner, index, 0), pin(owner, index, 1)};
        this.input = input;
        this.output = output;
        this.element = new DeviceElement(input, output);
    }

    public static SupplyPart output(BlockPos owner, int index, OutputSpec spec) {
        return new SupplyPart(owner, index, null, spec);
    }

    public static SupplyPart input(BlockPos owner, int index, InputSpec spec) {
        return new SupplyPart(owner, index, spec, null);
    }

    /** Live or plus (0) and neutral or minus (1). The first two nodes of the block are its own plug. */
    public static BlockPos pin(BlockPos owner, int index, int pin) {
        return WireNodes.host(owner, 2 + 2 * index + pin);
    }

    public double volts() {
        return output != null ? element.out.volts() : element.in.volts();
    }

    public double amps() {
        return output != null ? element.out.amps() : element.in.amps();
    }

    public double watts() {
        return output != null ? element.out.watts() : element.in.watts();
    }

    /** An AC output that was overloaded or shorted stays off until {@link #reset}. */
    public boolean isTripped() {
        return tripped;
    }

    public void reset() {
        tripped = false;
    }

    public void setTripped(boolean newTripped) {
        tripped = newTripped;
    }

    /** Forgets the readings of a port nothing is plugged into any more. */
    public void clear() {
        element.clear();
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (input != null) {
            element.stageInput(PortStatus.NOMINAL);
            return;
        }
        double limit = output.maxAmps().getAsDouble();
        shortTicks = ShortCircuit.across(element.out.volts(), element.out.amps(), element.emf(), limit) ? shortTicks + 1 : 0;
        overloadTicks = isACSource() && element.overloaded() ? overloadTicks + 1 : 0;
        if (shortTicks >= ShortCircuit.CONFIRM_TICKS || overloadTicks >= OVERLOAD_TICKS) {
            shortTicks = 0;
            overloadTicks = 0;
            tripped = isACSource();
            offTicks = RETRY_TICKS;
        } else if (offTicks > 0) {
            offTicks--;
        }
        element.stageOutput(!tripped && offTicks == 0);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos getBlockPos() {
        return place;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return pins.clone();
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{isACSource() ? TerminalRole.LIVE : TerminalRole.POSITIVE,
            isACSource() ? TerminalRole.NEUTRAL : TerminalRole.NEGATIVE};
    }

    @Override
    public boolean isActiveSource() {
        return element.emf() > 0.0;
    }

    @Override
    public boolean isACSource() {
        return output != null && output.frequencyHz() > 0.0;
    }

    @Override
    public double outputFrequencyHz() {
        return output != null ? output.frequencyHz() : 0.0;
    }

    @Override
    public void onFrequencyClash() {
        tripped = true;
    }

    @Override
    public Waveform outputWaveform() {
        return output != null ? output.waveform() : Waveform.SINE;
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        return output == null || isACSource() ? 0.0 : RippleFilter.switching(output.waveform().ripple(), farads);
    }

    @Override
    public double headroomWatts() {
        return output == null ? 0.0 : element.emf() * output.maxAmps().getAsDouble() - element.out.watts();
    }

    @Override
    public double spareLoadWatts() {
        return element.out.watts();
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return tripped ? DeviceFault.TRIPPED : offTicks > 0 ? DeviceFault.SHORT_CIRCUIT : DeviceFault.NONE;
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }
}
