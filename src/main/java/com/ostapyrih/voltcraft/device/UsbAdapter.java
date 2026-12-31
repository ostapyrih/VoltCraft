package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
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

/**
 * A 5 V adapter that sits in an outlet. It is no block of its own: the outlet holds it, and the grid sees it
 * as a device at a place that does not exist in the world.
 */
public final class UsbAdapter implements KernelAttachedBlock {
    /** A little above 5 V, as real ones, for the loss in the cable. */
    public static final double VOLTS = 5.1;
    public static final double MAX_AMPS = 2.0;
    public static final double EFFICIENCY = 0.82;
    /** What the EU allows an adapter of this size to draw with nothing connected. */
    public static final double IDLE_WATTS = 0.1;
    /** After a short circuit it tries again by itself. */
    private static final int RETRY_TICKS = 40;
    private static final double[] NO_STATE = {};

    private final BlockPos place;
    private final OutputSpec output = OutputSpec.dc(this::volts, () -> MAX_AMPS).internalResistance(0.05).ripple(0.02);
    private final DeviceElement element = new DeviceElement(
        InputSpec.constantPower(230.0, this::inputWatts).ac().range(100.0, 250.0), output);
    private boolean powered;
    private int shortTicks;
    private int offTicks;

    public UsbAdapter(BlockPos outlet, int index) {
        this.place = WireNodes.adapter(outlet, index);
    }

    private double volts() {
        return powered && offTicks == 0 ? VOLTS : 0.0;
    }

    private double inputWatts() {
        return IDLE_WATTS + element.out.watts() / EFFICIENCY;
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos getBlockPos() {
        return place;
    }

    /** Live and neutral pin, then plus and minus of the USB port. */
    @Override
    public BlockPos[] getTerminalPositions() {
        return new BlockPos[]{WireNodes.host(place, 0), WireNodes.host(place, 1), WireNodes.host(place, 2), WireNodes.host(place, 3)};
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.LIVE, TerminalRole.NEUTRAL, TerminalRole.POSITIVE, TerminalRole.NEGATIVE};
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        PortStatus status = element.nextInputStatus();
        powered = status.isPowered();
        shortTicks = ShortCircuit.across(element.out.volts(), element.out.amps(), element.emf(), MAX_AMPS) ? shortTicks + 1 : 0;
        if (shortTicks >= ShortCircuit.CONFIRM_TICKS) {
            shortTicks = 0;
            offTicks = RETRY_TICKS;
        } else if (offTicks > 0) {
            offTicks--;
        }
        element.stageInput(status);
        element.stageOutput(true);
    }

    /** What it takes from the outlet. */
    public double watts() {
        return element.in.watts();
    }

    public double outputVolts() {
        return element.out.volts();
    }

    public double outputAmps() {
        return element.out.amps();
    }

    @Override
    public boolean isActiveSource() {
        return element.emf() > 0.0;
    }

    @Override
    public Waveform outputWaveform() {
        return output.waveform();
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        return RippleFilter.switching(output.waveform().ripple(), farads);
    }

    @Override
    public double spareLoadWatts() {
        return element.out.watts();
    }

    @Override
    public PlugType plugType() {
        return PlugType.EURO;
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return element.isSurged() ? DeviceFault.TRIPPED : offTicks > 0 ? DeviceFault.SHORT_CIRCUIT : DeviceFault.NONE;
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }
}
