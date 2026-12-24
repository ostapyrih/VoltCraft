package com.ostapyrih.voltcraft.device;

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
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Lets a device described through the public API take part in the grid like VoltCraft's own blocks. */
public final class DeviceAdapter implements ElectricalDevice, KernelAttachedBlock {
    private static final String KEY = "voltcraft_device";
    private static final double[] NO_STATE = {};

    private final BlockEntity owner;
    @Nullable
    private final InputSpec inputSpec;
    @Nullable
    private final OutputSpec outputSpec;
    private final Runnable listener;
    private final RelativeSide[] sides;
    private final DeviceElement element;
    private final Port input = new Port();
    private final Port output = new Port();
    /** The output met another frequency or phase. */
    private boolean tripped;
    @Nullable
    private ServerLevel attachedTo;
    private BlockPos[] knownTerminals = {};

    private DeviceAdapter(Builder builder) {
        this.owner = builder.owner;
        this.inputSpec = builder.input;
        this.outputSpec = builder.output;
        this.listener = builder.listener;
        this.sides = builder.sides().toArray(RelativeSide[]::new);
        this.element = new DeviceElement(inputSpec, outputSpec);
    }

    private final class Port implements ElectricalPort {
        private PortReading reading = PortReading.NONE;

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
        input.reading = PortReading.NONE;
        output.reading = PortReading.NONE;
    }

    @Override
    public void save(CompoundTag tag) {
        if (element.isSurged() || tripped) {
            CompoundTag own = new CompoundTag();
            own.putBoolean("surged", element.isSurged());
            own.putBoolean("tripped", tripped);
            tag.put(KEY, own);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        CompoundTag own = tag.getCompound(KEY);
        element.setSurged(own.getBoolean("surged"));
        tripped = own.getBoolean("tripped");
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
        BlockPos[] out = new BlockPos[sides.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = owner.getBlockPos().relative(sides[i].resolve(facing));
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
    public TerminalRole[] getTerminalRoles() {
        List<TerminalRole> roles = new ArrayList<>();
        if (inputSpec != null) {
            roles.add(TerminalRole.plus(inputSpec.current()));
            roles.add(TerminalRole.minus(inputSpec.current()));
        }
        if (outputSpec != null) {
            CurrentType current = outputSpec.frequencyHz() > 0.0 ? CurrentType.AC : CurrentType.DC;
            roles.add(TerminalRole.plus(current));
            roles.add(TerminalRole.minus(current));
        }
        return roles.toArray(TerminalRole[]::new);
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
            input.reading = new PortReading(element.inputVolts, element.inputAmps, element.inputWatts, element.inputHz,
                island != null ? island.inputWaveform(getBlockPos()) : Waveform.DC, status);
        }
        if (outputSpec != null) {
            PortStatus status = tripped ? PortStatus.TRIPPED : element.emf() <= 0.0 ? PortStatus.NO_POWER
                : element.overloaded() ? PortStatus.OVERLOAD : PortStatus.NOMINAL;
            output.reading = new PortReading(element.outputVolts, element.outputAmps, element.outputWatts,
                outputSpec.frequencyHz(), outputSpec.waveform(), status);
        }
        listener.run();
        if (inputSpec != null) {
            element.stageInput(element.isSurged() ? PortStatus.SURGE : input.reading.status());
        }
        if (outputSpec != null) {
            element.stageOutput(!tripped);
        }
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
    public double spareLoadWatts() {
        return element.outputWatts;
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

        private List<RelativeSide> sides() {
            List<RelativeSide> sides = new ArrayList<>();
            if (input != null) {
                sides.add(input.plus());
                sides.add(input.minus());
            }
            if (output != null) {
                sides.add(output.plus());
                sides.add(output.minus());
            }
            return sides;
        }

        @Override
        public ElectricalDevice build() {
            List<RelativeSide> sides = sides();
            if (sides.isEmpty()) {
                throw new IllegalStateException("An electrical device needs an input or an output");
            }
            Set<RelativeSide> distinct = EnumSet.copyOf(sides);
            if (distinct.size() < sides.size()) {
                throw new IllegalStateException("Two terminals share a side: " + sides);
            }
            return new DeviceAdapter(this);
        }
    }
}
