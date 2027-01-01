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

import java.util.function.DoubleSupplier;

/**
 * A small power supply that sits in an outlet or is built into a USB socket. It is no block of its own: the outlet
 * holds it, and the grid sees it as a device at a place that does not exist in the world.
 */
public final class PowerAdapter implements KernelAttachedBlock {
    /** What there is to buy. The idle draw is what the EU allows for the size. */
    public enum Kind {
        /** A little above 5 V, as real ones, for the loss in the cable. */
        USB(PlugType.USB, 5.1, 2.0, 0.82, 0.1),
        /** Those with a round plug; the efficiency is the least the EU allows for the size. */
        DC_9(PlugType.DC, 9.0, 2.0, 0.85, 0.1),
        DC_12(PlugType.DC, 12.0, 2.0, 0.86, 0.1),
        DC_16(PlugType.DC, 16.0, 2.0, 0.87, 0.1),
        DC_18(PlugType.DC, 18.0, 2.0, 0.87, 0.1),
        DC_21(PlugType.DC, 21.0, 2.0, 0.88, 0.1),
        DC_24(PlugType.DC, 24.0, 2.0, 0.88, 0.1),
        /** Gives what the device asks for: up to 15 V with 3 A, 20 V with 5 A, and nothing without a device. */
        USB_C(PlugType.USB_C, 20.0, 5.0, 0.90, 0.2),
        /** Both ports of a wall socket together. */
        USB_SOCKET(PlugType.USB, 5.1, 3.0, 0.85, 0.1),
        /** The same, fed by a battery of 12 or 24 V. */
        USB_SOCKET_DC(PlugType.USB, 5.1, 3.0, 0.90, 0.05);

        private final PlugType plug;
        private final double volts;
        private final double maxAmps;
        private final double efficiency;
        private final double idleWatts;

        Kind(PlugType plug, double volts, double maxAmps, double efficiency, double idleWatts) {
            this.plug = plug;
            this.volts = volts;
            this.maxAmps = maxAmps;
            this.efficiency = efficiency;
            this.idleWatts = idleWatts;
        }

        /** The cord that fits it. */
        public PlugType plug() {
            return plug;
        }

        public double volts() {
            return volts;
        }

        public double maxAmps() {
            return maxAmps;
        }

        public double efficiency() {
            return efficiency;
        }

        public double idleWatts() {
            return idleWatts;
        }

        public boolean isFedByDc() {
            return this == USB_SOCKET_DC;
        }

        private InputSpec input(DoubleSupplier watts) {
            return isFedByDc() ? InputSpec.constantPower(12.0, watts).dc().range(9.0, 32.0)
                : InputSpec.constantPower(230.0, watts).ac().range(100.0, 250.0);
        }
    }

    private static final double[] USB_C_STEPS = {20.0, 15.0, 9.0, 5.0};
    /** From this voltage on a USB-C charger gives its full current. */
    private static final double USB_C_FULL_VOLTS = 20.0;
    private static final double USB_C_LOW_AMPS = 3.0;
    /** After a short circuit it tries again by itself. */
    private static final int RETRY_TICKS = 40;
    private static final double[] NO_STATE = {};

    private final Kind kind;
    private final BlockPos place;
    private final BlockPos pins;
    /** Voltage the device on the cable asks for, 0 without one. */
    private final DoubleSupplier wanted;
    private final OutputSpec output = OutputSpec.dc(this::volts, this::maxAmps).internalResistance(0.05).ripple(0.02);
    private final DeviceElement element;
    private boolean powered;
    private int shortTicks;
    private int offTicks;

    private PowerAdapter(Kind kind, BlockPos place, BlockPos pins, DoubleSupplier wanted) {
        this.kind = kind;
        this.place = place;
        this.pins = pins;
        this.wanted = wanted;
        this.element = new DeviceElement(kind.input(this::inputWatts), output);
    }

    /** @param wanted voltage the device on its cable asks for, 0 without one; only USB-C listens */
    public static PowerAdapter in(BlockPos outlet, int index, Kind kind, DoubleSupplier wanted) {
        BlockPos place = WireNodes.adapter(outlet, index);
        return new PowerAdapter(kind, place, place, wanted);
    }

    /** Part of the socket at {@code pos}: its pins are the first four nodes of that fixture. */
    public static PowerAdapter builtInto(BlockPos pos, Kind kind) {
        return new PowerAdapter(kind, WireNodes.adapter(pos, 0), pos, () -> 0.0);
    }

    public Kind kind() {
        return kind;
    }

    /** The highest step that is not above what the device asks for. */
    public static double usbC(double wanted) {
        for (double step : USB_C_STEPS) {
            if (step <= wanted) {
                return step;
            }
        }
        return 0.0;
    }

    private double volts() {
        return !powered || offTicks > 0 ? 0.0 : kind == Kind.USB_C ? usbC(wanted.getAsDouble()) : kind.volts;
    }

    private double maxAmps() {
        return kind == Kind.USB_C && wanted.getAsDouble() < USB_C_FULL_VOLTS ? USB_C_LOW_AMPS : kind.maxAmps;
    }

    private double inputWatts() {
        return kind.idleWatts + element.out.watts() / kind.efficiency;
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos getBlockPos() {
        return place;
    }

    /** Live and neutral pin, or plus and minus of a battery, then plus and minus of the output. */
    @Override
    public BlockPos[] getTerminalPositions() {
        return new BlockPos[]{WireNodes.host(pins, 0), WireNodes.host(pins, 1), WireNodes.host(pins, 2), WireNodes.host(pins, 3)};
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{kind.isFedByDc() ? TerminalRole.POSITIVE : TerminalRole.LIVE,
            kind.isFedByDc() ? TerminalRole.NEGATIVE : TerminalRole.NEUTRAL, TerminalRole.POSITIVE, TerminalRole.NEGATIVE};
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        PortStatus status = element.nextInputStatus();
        powered = status.isPowered();
        shortTicks = ShortCircuit.across(element.out.volts(), element.out.amps(), element.emf(), maxAmps()) ? shortTicks + 1 : 0;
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
