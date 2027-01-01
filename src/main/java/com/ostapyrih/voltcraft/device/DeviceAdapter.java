package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.PlugType;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import java.util.Collections;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.api.device.CurrentType;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.ElectricalPort;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleSupplier;

/** Lets a device described through the public API take part in the grid like VoltCraft's own blocks. */
public final class DeviceAdapter implements ElectricalDevice, KernelAttachedBlock {
    private static final String KEY = "voltcraft_device";
    private static final double[] NO_STATE = {};
    private static final int[] NO_PINS = {};
    private static final int[] PINS = {0, 1};
    /** Pin of every terminal: each line in turn with the common neutral. */
    private static final int[] THREE_PHASE_PINS = {0, 1, 2, 1, 3, 1};
    private static final List<TerminalRole> THREE_LINES = List.of(TerminalRole.LINE_1, TerminalRole.LINE_2, TerminalRole.LINE_3);

    private final BlockEntity owner;
    @Nullable
    private final InputSpec inputSpec;
    @Nullable
    private final OutputSpec outputSpec;
    private final Runnable listener;
    private final DoubleSupplier temperature;
    private final RelativeSide[] sides;
    private final DeviceElement element;
    private final Port input = new Port();
    private final Port output = new Port();
    /** The output met another frequency or phase. */
    private boolean tripped;
    /** The output tripped on a short circuit, not on another source. */
    private boolean shorted;
    private int shortTicks;
    @Nullable
    private ServerLevel attachedTo;
    private BlockPos[] knownTerminals = {};

    private DeviceAdapter(Builder builder) {
        this.owner = builder.owner;
        this.inputSpec = builder.input;
        this.outputSpec = builder.output;
        this.listener = builder.listener;
        this.temperature = builder.temperature;
        this.sides = builder.sides().toArray(RelativeSide[]::new);
        this.element = new DeviceElement(inputSpec, outputSpec);
    }

    private final class Port implements ElectricalPort {
        private PortReading reading = PortReading.NONE;
        private List<PortReading> lines = List.of(PortReading.NONE);
        private PhaseOrder phaseOrder = PhaseOrder.NONE;

        private void clear() {
            reading = PortReading.NONE;
            lines = List.of(PortReading.NONE);
            phaseOrder = PhaseOrder.NONE;
        }

        @Override
        public List<PortReading> lines() {
            return lines;
        }

        @Override
        public PhaseOrder phaseOrder() {
            return phaseOrder;
        }

        @Override
        public PortReading reading() {
            return reading;
        }

        @Override
        public boolean isLatched() {
            return this == input ? element.isSurged() : tripped;
        }

        @Override
        public void reset() {
            if (this == input) {
                element.setSurged(false);
            } else {
                tripped = false;
                shorted = false;
            }
            owner.setChanged();
        }
    }

    // ==================== ElectricalDevice ====================

    @Override
    public ElectricalPort input() {
        if (inputSpec == null) {
            throw new IllegalStateException("This device has no input");
        }
        return input;
    }

    @Override
    public ElectricalPort output() {
        if (outputSpec == null) {
            throw new IllegalStateException("This device has no output");
        }
        return output;
    }

    @Override
    public void attach() {
        if (owner.getLevel() instanceof ServerLevel level) {
            attachedTo = level;
            knownTerminals = getTerminalPositions();
            GridManager.get(level).putAttachedBlock(this);
        }
    }

    @Override
    public void detach() {
        if (attachedTo != null) {
            GridManager.get(attachedTo).removeAttachedBlock(this);
            attachedTo = null;
        }
        element.clear();
        input.clear();
        output.clear();
    }

    @Override
    public void save(CompoundTag tag) {
        if (element.isSurged() || tripped) {
            CompoundTag own = new CompoundTag();
            own.putBoolean("surged", element.isSurged());
            own.putBoolean("tripped", tripped);
            own.putBoolean("shorted", shorted);
            tag.put(KEY, own);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        CompoundTag own = tag.getCompound(KEY);
        element.setSurged(own.getBoolean("surged"));
        tripped = own.getBoolean("tripped");
        shorted = own.getBoolean("shorted");
    }

    // ==================== KernelAttachedBlock ====================

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos getBlockPos() {
        return owner.getBlockPos();
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        Direction facing = facing();
        int[] pinNodes = !hasPlug() ? NO_PINS : plugType().lines() == 1 ? PINS : THREE_PHASE_PINS;
        int pins = pinNodes.length;
        BlockPos[] out = new BlockPos[pins + sides.length];
        for (int i = 0; i < pins; i++) {
            out[i] = WireNodes.host(owner.getBlockPos(), pinNodes[i]);
        }
        for (int i = 0; i < sides.length; i++) {
            out[pins + i] = owner.getBlockPos().relative(sides[i].resolve(facing));
        }
        return out;
    }

    private Direction facing() {
        for (Property<?> property : owner.getBlockState().getProperties()) {
            if (property.getName().equals("facing") && owner.getBlockState().getValue(property) instanceof Direction facing) {
                return facing;
            }
        }
        return Direction.NORTH;
    }

    @Override
    public OutletHost outlets() {
        return owner instanceof OutletHost host ? host : null;
    }

    @Override
    public PlugType plugType() {
        return inputSpec != null ? inputSpec.plugType() : null;
    }

    /** Whether a supply of so many volts is right for it. */
    public boolean acceptsVolts(double volts) {
        return inputSpec == null || volts >= inputSpec.minVolts() && volts <= inputSpec.maxVolts();
    }

    /** What it is made for, and so what it asks a USB-C charger for; 0 without an input. */
    public double nominalVolts() {
        return inputSpec != null ? inputSpec.nominalVolts() : 0.0;
    }

    @Override
    public java.util.Set<PlugType> cordTypes() {
        return inputSpec != null ? inputSpec.cords() : java.util.Set.of();
    }

    /** Null when the mod did not say where the cord goes. */
    @Nullable
    @Override
    public Inlet inlet() {
        InputSpec.Cord cord = inputSpec != null ? inputSpec.cord() : null;
        if (cord == null) {
            return null;
        }
        Direction facing = facing();
        return new Inlet(modelPoint(facing, cord.x(), cord.y(), cord.z()), cord.side().resolve(facing));
    }

    /** A point in pixels of the block model facing north, turned with the block. */
    public static Vec3 modelPoint(Direction facing, double x, double y, double z) {
        return new Vec3(0.5, 0.5, 0.5).add(along(RelativeSide.RIGHT, facing, x)).add(along(RelativeSide.TOP, facing, y))
            .add(along(RelativeSide.BACK, facing, z));
    }

    private static Vec3 along(RelativeSide side, Direction facing, double pixels) {
        return Vec3.atLowerCornerOf(side.resolve(facing).getNormal()).scale(pixels / 16.0 - 0.5);
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        List<TerminalRole> roles = new ArrayList<>();
        if (inputSpec != null) {
            addRoles(roles, inputSpec.current(), !inputSpec.moreLines().isEmpty());
        }
        if (outputSpec != null) {
            CurrentType current = outputSpec.frequencyHz() > 0.0 ? CurrentType.AC : CurrentType.DC;
            addRoles(roles, current, !outputSpec.moreLines().isEmpty());
        }
        return roles.toArray(TerminalRole[]::new);
    }

    private static void addRoles(List<TerminalRole> roles, CurrentType current, boolean threePhase) {
        for (TerminalRole live : threePhase ? THREE_LINES : List.of(TerminalRole.plus(current))) {
            roles.add(live);
            roles.add(TerminalRole.minus(current));
        }
    }

    @Override
    public int outputTerminal() {
        return inputSpec == null ? 0 : 2 * (1 + inputSpec.moreLines().size());
    }

    @Override
    public double[] outputPhaseOffsets() {
        return outputSpec != null && !outputSpec.moreLines().isEmpty() ? THREE_PHASE : SINGLE_PHASE;
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (owner.isRemoved()) {
            return;
        }
        BlockPos[] terminals = getTerminalPositions();
        if (!Arrays.equals(terminals, knownTerminals)) {
            // The block was turned.
            knownTerminals = terminals;
            GridManager.get(world).putAttachedBlock(this);
        }
        if (inputSpec != null) {
            boolean wasSurged = element.isSurged();
            PortStatus status = element.nextInputStatus();
            if (wasSurged != element.isSurged()) {
                owner.setChanged();
            }
            IslandContext island = GridManager.get(world).getIslandOf(this);
            Waveform waveform = island != null ? island.inputWaveform(getBlockPos()) : Waveform.DC;
            input.reading = new PortReading(element.in.volts(), element.in.amps(), element.in.watts(), element.inputHz,
                waveform, status);
            input.lines = element.in.lines().stream().map(line -> new PortReading(line.volts(), line.amps(), line.watts(),
                element.inputHz, waveform, status.isPowered() || status == PortStatus.BROWNOUT
                    ? element.lineStatus(line.volts()) : status)).toList();
            input.phaseOrder = element.in.phaseOrder();
        }
        if (outputSpec != null) {
            tripOnShort(world);
            PortStatus status = tripped ? PortStatus.TRIPPED : element.emf() <= 0.0 ? PortStatus.NO_POWER
                : element.overloaded() ? PortStatus.OVERLOAD : PortStatus.NOMINAL;
            output.reading = new PortReading(element.out.volts(), element.out.amps(), element.out.watts(),
                outputSpec.frequencyHz(), outputSpec.waveform(), status);
            output.lines = element.out.lines().stream().map(line -> new PortReading(line.volts(), line.amps(), line.watts(),
                outputSpec.frequencyHz(), outputSpec.waveform(), status)).toList();
            output.phaseOrder = element.out.phaseOrder();
        }
        listener.run();
        if (inputSpec != null) {
            element.stageInput(element.isSurged() ? PortStatus.SURGE : input.reading.status());
        }
        if (outputSpec != null) {
            element.stageOutput(!tripped);
        }
    }

    private void tripOnShort(ServerLevel world) {
        if (tripped) {
            return;
        }
        double rated = outputSpec.maxAmps().getAsDouble();
        boolean now = ShortCircuit.across(element.out.volts(), element.out.amps(), element.emf(), rated)
            || element.out.lines().stream().anyMatch(line -> ShortCircuit.across(line.volts(), line.amps(), element.emf(), rated));
        shortTicks = now ? shortTicks + 1 : 0;
        if (shortTicks >= ShortCircuit.CONFIRM_TICKS) {
            shortTicks = 0;
            tripped = true;
            shorted = true;
            ShortCircuitEffects.spark(world, getBlockPos());
            owner.setChanged();
        }
    }

    public boolean isShorted() {
        return shorted;
    }

    @Override
    public boolean isActiveSource() {
        return outputSpec != null && element.emf() > 0.0;
    }

    @Override
    public boolean isACSource() {
        return outputSpec != null && outputSpec.frequencyHz() > 0.0;
    }

    @Override
    public Waveform outputWaveform() {
        return outputSpec != null ? outputSpec.waveform() : Waveform.SINE;
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        return owner instanceof RippleFilter filter ? filter.outputRipple(farads, ohms)
            : outputSpec == null ? 0.0 : RippleFilter.switching(outputSpec.waveform().ripple(), farads);
    }

    @Override
    public double capacitanceFarads() {
        return owner instanceof RippleFilter filter ? filter.capacitanceFarads() : 0.0;
    }

    @Override
    public double getTemperatureCelsius() {
        return temperature.getAsDouble();
    }

    @Override
    public double headroomWatts() {
        return outputSpec == null ? 0.0
            : element.emf() * outputSpec.maxAmps().getAsDouble() - element.out.watts() / Math.max(1, element.outputPairs());
    }

    @Override
    public double spareLoadWatts() {
        return element.out.watts();
    }

    @Override
    public double outputFrequencyHz() {
        return outputSpec != null ? outputSpec.frequencyHz() : 0.0;
    }

    @Override
    public void onFrequencyClash() {
        tripped = true;
        owner.setChanged();
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (shorted) {
            return DeviceFault.SHORT_CIRCUIT;
        }
        if (inputSpec == null) {
            return tripped ? DeviceFault.TRIPPED : element.emf() > 0.0 ? DeviceFault.NONE : DeviceFault.NOT_RUNNING;
        }
        if (volts > DeviceElement.SURGE_MARGIN * inputSpec.maxVolts()) {
            return DeviceFault.OVERVOLTAGE;
        }
        return switch (input.reading.status()) {
            case SURGE -> element.isSurged() ? DeviceFault.TRIPPED : DeviceFault.OVERVOLTAGE;
            case OVERVOLTAGE -> DeviceFault.OVERVOLTAGE;
            case BROWNOUT -> DeviceFault.UNDERVOLTAGE;
            case WRONG_CURRENT -> DeviceFault.WRONG_CURRENT;
            case REVERSED -> DeviceFault.REVERSED;
            default -> DeviceFault.NONE;
        };
    }

    static final class Builder implements ElectricalDevice.Builder {
        private final BlockEntity owner;
        private InputSpec input;
        private OutputSpec output;
        private Runnable listener = () -> { };
        private DoubleSupplier temperature = () -> Double.NaN;

        Builder(BlockEntity owner) {
            this.owner = Objects.requireNonNull(owner, "owner");
        }

        @Override
        public Builder input(InputSpec spec) {
            this.input = Objects.requireNonNull(spec, "spec");
            return this;
        }

        @Override
        public Builder output(OutputSpec spec) {
            this.output = Objects.requireNonNull(spec, "spec");
            return this;
        }

        @Override
        public Builder onTick(Runnable newListener) {
            this.listener = Objects.requireNonNull(newListener, "listener");
            return this;
        }

        @Override
        public Builder temperature(DoubleSupplier celsius) {
            this.temperature = Objects.requireNonNull(celsius, "celsius");
            return this;
        }

        private List<RelativeSide> sides() {
            List<RelativeSide> sides = new ArrayList<>();
            if (input != null && !input.plugged()) {
                addSides(sides, input.plus(), input.minus(), input.moreLines());
            }
            if (output != null) {
                addSides(sides, output.plus(), output.minus(), output.moreLines());
            }
            return sides;
        }

        /** Pairs of line and neutral; three lines share one neutral. */
        private static void addSides(List<RelativeSide> sides, RelativeSide first, RelativeSide neutral, List<RelativeSide> more) {
            sides.add(first);
            sides.add(neutral);
            for (RelativeSide line : more) {
                sides.add(line);
                sides.add(neutral);
            }
        }

        @Override
        public ElectricalDevice build() {
            List<RelativeSide> sides = sides();
            if (sides.isEmpty() && input == null) {
                throw new IllegalStateException("An electrical device needs an input or an output");
            }
            // The screws of one port may sit side by side; those of two ports would be mixed up.
            int inputs = input == null || input.plugged() ? 0 : 2 + 2 * input.moreLines().size();
            if (!Collections.disjoint(sides.subList(0, inputs), sides.subList(inputs, sides.size()))) {
                throw new IllegalStateException("Input and output share a side: " + sides);
            }
            return new DeviceAdapter(this);
        }
    }
}
