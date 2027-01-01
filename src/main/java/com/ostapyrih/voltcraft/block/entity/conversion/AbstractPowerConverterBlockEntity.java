package com.ostapyrih.voltcraft.block.entity.conversion;

import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import com.ostapyrih.voltcraft.simulation.grid.RippleFilter;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.world.MenuProvider;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;

/**
 * Base block entity for multi-port conversion hardware (DC converters,
 * rectifiers, inverters): input side draws staged demand, output side sources staged EMF,
 * with no galvanic coupling between the pairs. Converters hold no kernel state;
 * trips and demand/EMF staging run in the discrete phase.
 */
public abstract class AbstractPowerConverterBlockEntity extends BlockEntity implements KernelAttachedBlock, MenuProvider {

    // --- Simulation timestep / shared thresholds ---
    private static final double TICK_DELTA_SECONDS = 0.05;
    private static final double DEAD_RAIL_VOLTAGE = 1.0;
    private static final double MIN_EFFICIENCY_FLOOR = 0.1;
    private static final double IDLE_DRAW_WATTS = 2.0;
    private static final int DEFAULT_TRIP_GRACE_TICKS = 40; // 2-second grace so circuit solves/voltages establish before re-tripping

    // --- Output throttling / brownout classification ---
    private static final double THROTTLE_ONSET_MARGIN = 1.10; // throttle engages below 110% of minVin
    private static final double MIN_THROTTLE = 0.1;

    // --- Thermal model ---
    private static final double AMBIENT_TEMPERATURE_C = 20.0;
    private static final double MIN_RATED_POWER_W = 100.0;
    private static final double MIN_BASE_COOLING_COEFF = 1.5;
    private static final double COOLING_COEFF_DIVISOR = 40.0;
    private static final double FAN_ONSET_TEMPERATURE_C = 45.0;
    private static final double FAN_MAX_BONUS = 2.5;
    private static final double FAN_RAMP_RANGE_C = 20.0;
    private static final double MIN_HEAT_CAPACITY = 120.0;
    private static final double HEAT_CAPACITY_FACTOR = 0.25;

    // --- Misc defaults ---
    private static final double DEFAULT_TARGET_OUTPUT_VOLTAGE = 12.0;
    private static final double DEFAULT_TEMPERATURE_C = 20.0;
    private static final double UNINITIALIZED_DEMAND_WATTS = -1.0;
    private static final double NOMINAL_INPUT_VOLTAGE_DEFAULT = 48.0;
    private static final double SERVO_TARGET_MULTIPLIER = 1.15;
    private static final double SERVO_TARGET_OFFSET_V = 0.5;

    /** Frequency of the input network at the last tick; 0 for DC. */
    protected double inputFrequencyHz = 0.0;
    protected double inputVoltage = 0.0;
    protected double inputCurrentAmps = 0.0;
    protected double inputPowerWatts = 0.0;

    protected double outputVoltageEmf = 0.0;
    protected double actualOutputVoltage = 0.0;
    protected double outputCurrentAmps = 0.0;
    protected double outputPowerWatts = 0.0;

    protected double targetOutputVoltage = DEFAULT_TARGET_OUTPUT_VOLTAGE;
    protected double temperatureCelsius = DEFAULT_TEMPERATURE_C;
    protected boolean tripped = false;
    protected int tripGraceTicks = 0;
    /** An electronic output stops, waits and tries again for as long as the short lasts. */
    private static final int SHORT_PAUSE_TICKS = 40;
    private static final double ELECTRONIC_SHORT_MULTIPLE = 2.0;
    private static final double PASSIVE_SHORT_MULTIPLE = 15.0;
    protected boolean shorted;
    private int shortTicks;
    private int shortPause;

    protected double lastDemandWatts = UNINITIALIZED_DEMAND_WATTS;

    protected ElectricalState reportedState = ElectricalState.OFF;

    // --- Kernel path: BE-owned adapter state ---
    private final double[] stateArray = ConverterElement.newStateArray();
    private int loopLevel;
    private final double[] telemetryCell = new double[ConverterElement.TELE_LEN];
    private final ElectricalElement element = new ConverterElement(
        this::isTripped, this::getStagedInputDemandWatts, this::getStagedOutputEmf,
        this::getStagingNominalInputVoltage, this::getInputConstantPowerFloorVolts,
        getOutputSourceResistance(), hasOutputDiode(), telemetryCell);
    /** Staged input demand in watts, consumed read-only by the stamp. */
    protected double stagedInputDemandWatts = 0.0;
    /** Staged output EMF in volts, consumed read-only by the stamp. */
    protected double stagedOutputEmf = 0.0;
    /** Shape of the voltage on the input pair, refreshed every tick. */
    protected Waveform inputWaveform = Waveform.DC;


    protected final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            int inCurr = (int) Math.round(inputCurrentAmps * 100.0);
            int inPow = (int) Math.round(inputPowerWatts * 10.0);
            int outCurr = (int) Math.round(outputCurrentAmps * 100.0);
            int outPow = (int) Math.round(outputPowerWatts * 10.0);
            double dispOutV = actualOutputVoltage > 0.1 ? actualOutputVoltage : outputVoltageEmf;

            return switch (index) {
                case ConverterScreenHandler.PROP_INPUT_VOLTAGE_X10 -> (int) Math.round(inputVoltage * 10.0);
                case ConverterScreenHandler.PROP_INPUT_CURRENT_LOW -> ConverterScreenHandler.packLow(inCurr);
                case ConverterScreenHandler.PROP_INPUT_CURRENT_HIGH -> ConverterScreenHandler.packHigh(inCurr);
                case ConverterScreenHandler.PROP_INPUT_POWER_LOW -> ConverterScreenHandler.packLow(inPow);
                case ConverterScreenHandler.PROP_INPUT_POWER_HIGH -> ConverterScreenHandler.packHigh(inPow);

                case ConverterScreenHandler.PROP_OUTPUT_VOLTAGE_X10 -> (int) Math.round(dispOutV * 10.0);
                case ConverterScreenHandler.PROP_OUTPUT_CURRENT_LOW -> ConverterScreenHandler.packLow(outCurr);
                case ConverterScreenHandler.PROP_OUTPUT_CURRENT_HIGH -> ConverterScreenHandler.packHigh(outCurr);
                case ConverterScreenHandler.PROP_OUTPUT_POWER_LOW -> ConverterScreenHandler.packLow(outPow);
                case ConverterScreenHandler.PROP_OUTPUT_POWER_HIGH -> ConverterScreenHandler.packHigh(outPow);

                case ConverterScreenHandler.PROP_TARGET_VOLTAGE_X10 -> (int) Math.round(targetOutputVoltage * 10.0);
                case ConverterScreenHandler.PROP_TEMPERATURE_X10 -> (int) Math.round(temperatureCelsius * 10.0);
                case ConverterScreenHandler.PROP_EFFICIENCY_X10 -> (int) Math.round(shownEfficiency() * 1000.0);
                case ConverterScreenHandler.PROP_THD_X10 -> (int) Math.round(getTotalHarmonicDistortion() * 10.0);
                case ConverterScreenHandler.PROP_STATE_ORDINAL -> getElectricalState().ordinal();
                case ConverterScreenHandler.PROP_FLAGS -> {
                    int flags = 0;
                    if (tripped) flags |= 1;
                    if (isOutputConfigurable()) flags |= 2;
                    if (isGridTie()) flags |= 4;
                    if (isCharging()) flags |= 8;
                    if (findsBankItself()) flags |= 16;
                    yield flags;
                }
                case ConverterScreenHandler.PROP_INPUT_PORT_DIR -> screwSide(0, getInputPortDirection()).ordinal();
                case ConverterScreenHandler.PROP_OUTPUT_PORT_DIR -> screwSide(2, getOutputPortDirection()).ordinal();
                case ConverterScreenHandler.PROP_TYPE_KIND -> getTypeKind();
                case ConverterScreenHandler.PROP_NOMINAL_INPUT_VOLTAGE_X10 -> (int) Math.round(getNominalInputVoltage() * 10.0);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == ConverterScreenHandler.PROP_TARGET_VOLTAGE_X10) {
                setTargetOutputVoltage(value / 10.0);
                setChanged();
            } else if (index == ConverterScreenHandler.PROP_NOMINAL_INPUT_VOLTAGE_X10) {
                setNominalInputVoltage(value / 10.0);
                setChanged();
            } else if (index == ConverterScreenHandler.PROP_FLAGS) {
                if ((value & 1) == 0 && tripped) {
                    resetTrip();
                }
            }
        }

        @Override
        public int getCount() {
            return ConverterScreenHandler.PROPERTY_COUNT;
        }
    };

    public AbstractPowerConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ContainerData getPropertyDelegate() {
        return propertyDelegate;
    }

    public boolean isOutputConfigurable() {
        return false;
    }

    public int getTypeKind() {
        return 0;
    }

    /** Whether it sets itself to the voltage of its battery. */
    public boolean findsBankItself() {
        return false;
    }

    public double getNominalInputVoltage() {
        return NOMINAL_INPUT_VOLTAGE_DEFAULT;
    }

    public double getServoTargetVoltage() {
        return getMinInputVoltage() * SERVO_TARGET_MULTIPLIER + SERVO_TARGET_OFFSET_V;
    }

    public void setNominalInputVoltage(double voltage) {
        this.tripGraceTicks = DEFAULT_TRIP_GRACE_TICKS;
    }

    /**
     * Output Thevenin series resistance in ohms. Base converters use the soft
     * {@link ConverterElement#SOURCE_R_OHM}; constant-voltage regulators
     * (charge controllers) override with a stiff value so the charger holds
     * absorption voltage against a stiff battery instead of being back-driven.
     * Called during field initialization; overrides must return a constant.
     */
    protected double getOutputSourceResistance() {
        return ConverterElement.SOURCE_R_OHM;
    }

    /** Whether a hotter output bus is blocked. Called during field initialization; return a constant. */
    protected boolean hasOutputDiode() {
        return false;
    }

    /**
     * Raw signed output power telemetry from the last solve (watts,
     * positive when delivering). Unlike {@link #getOutputPowerWatts()}, the
     * sign is preserved so SINKING (negative, restrike transient) reads
     * distinctly from idle.
     */
    protected double getRawOutputPowerWatts() {
        return telemetryCell[ConverterElement.TELE_P_OUT];
    }

    public double getOutputFrequency() {
        return 0.0;
    }

    @Override
    public double outputRipple(double farads, double ohms) {
        return RippleFilter.switching(RippleFilter.SWITCHING_RIPPLE, farads);
    }

    @Override
    public double spareLoadWatts() {
        return getRawOutputPowerWatts();
    }

    @Override
    public double outputFrequencyHz() {
        return getOutputFrequency();
    }

    public boolean acceptsInputFrequency(double frequencyHz) {
        return true;
    }

    public boolean isOutputCurrentRegulated() {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new ConverterScreenHandler(syncId, playerInventory, this.worldPosition, this.propertyDelegate);
    }

    /** The face with the screws of a pair, for the window. */
    protected Direction screwSide(int first, Direction otherwise) {
        BlockPos[] outside = getTerminalPositions();
        Direction side = first < outside.length ? Direction.fromDelta(outside[first].getX() - worldPosition.getX(),
            outside[first].getY() - worldPosition.getY(), outside[first].getZ() - worldPosition.getZ()) : null;
        return side != null ? side : otherwise;
    }

    public Direction getInputPortDirection() {
        if (getBlockState().hasProperty(AbstractPowerConverterBlock.FACING)) {
            return getBlockState().getValue(AbstractPowerConverterBlock.FACING).getOpposite();
        }
        return Direction.NORTH;
    }

    public Direction getOutputPortDirection() {
        if (getBlockState().hasProperty(AbstractPowerConverterBlock.FACING)) {
            return getBlockState().getValue(AbstractPowerConverterBlock.FACING);
        }
        return Direction.SOUTH;
    }

    public boolean isInputPort(Direction side) {
        return side == getInputPortDirection();
    }

    public boolean isOutputPort(Direction side) {
        return side == getOutputPortDirection();
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (shorted) {
            return DeviceFault.SHORT_CIRCUIT;
        }
        if (isTripped()) {
            return DeviceFault.TRIPPED;
        }
        if (!acceptsInputFrequency(frequencyHz)) {
            return DeviceFault.WRONG_CURRENT;
        }
        if (volts < getMinInputVoltage()) {
            return DeviceFault.UNDERVOLTAGE;
        }
        return volts > getMaxInputVoltage() * ConverterElement.OVERVOLTAGE_MARGIN ? DeviceFault.OVERVOLTAGE : DeviceFault.NONE;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    /**
     * Staged input demand in watts from the last {@link #tickElectrical} pass (GUI cache).
     */
    protected double getStagedInputDemandWatts() {
        return stagedInputDemandWatts;
    }

    /**
     * Staged output EMF in volts from the last {@link #tickElectrical} pass (GUI cache).
     */
    protected double getStagedOutputEmf() {
        return stagedOutputEmf;
    }

    /**
     * DC input voltage below which the kernel stops treating the input as a
     * constant-power draw: the UVLO trip threshold ({@code 0.9 * minVin}). Below
     * it the converter would be locked out, so it must not pull a weak source
     * down onto the collapsed branch of P = V*I.
     */
    protected double getInputConstantPowerFloorVolts() {
        return ConverterElement.UVLO_TRIP_MARGIN * getMinInputVoltage();
    }

    /**
     * Nominal input voltage used only for the AC resistive-fallback stamp.
     */
    protected double getStagingNominalInputVoltage() {
        return (getMinInputVoltage() + getMaxInputVoltage()) * 0.5;
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.POSITIVE, TerminalRole.NEGATIVE, TerminalRole.POSITIVE, TerminalRole.NEGATIVE};
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return Terminals.pairs(worldPosition, readFacing().getOpposite(), readFacing());
    }

    protected final Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, AbstractPowerConverterBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return ConverterElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        ConverterElement.assignState(stateArray, state);
    }

    @Override
    public boolean isActiveSource() {
        return ConverterElement.isActiveSource(tripped, stagedOutputEmf);
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        doTickElectrical(world);
    }

    /**
     * Guard-free discrete implementation. Subclasses with extra per-tick work
     * override {@link #tickElectrical} with their own claim and call this
     * (never {@code super.tickElectrical}, whose claim would already be spent
     * and skip staging entirely).
     */
    protected void doTickElectrical(ServerLevel world) {
        double telePOut = telemetryCell[ConverterElement.TELE_P_OUT];
        double teleVIn = telemetryCell[ConverterElement.TELE_V_IN];
        double teleVOut = telemetryCell[ConverterElement.TELE_V_OUT];
        double teleIOut = telemetryCell[ConverterElement.TELE_I_OUT];

        // Snapshot the demand that fed the just-solved tick before re-staging.
        double prevDemandWatts = stagedInputDemandWatts;

        // GUI-visible caches follow previous-tick telemetry (Item 12 staging).
        this.inputVoltage = teleVIn;
        this.inputPowerWatts = Math.max(0.0, prevDemandWatts);
        this.inputCurrentAmps = teleVIn > ConverterElement.DEAD_RAIL_VOLTS
            ? Math.max(0.0, prevDemandWatts) / Math.max(1.0, teleVIn) : 0.0;
        this.outputPowerWatts = Math.max(0.0, Double.isFinite(telePOut) ? telePOut : 0.0);
        this.actualOutputVoltage = teleVOut;
        this.outputCurrentAmps = Math.max(0.0, Double.isFinite(teleIOut) ? teleIOut : 0.0);

        double minVin = getMinInputVoltage();
        double maxVin = getMaxInputVoltage();
        // A transformer needs alternating flux, a chopper needs DC: the wrong waveform powers nothing.
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        this.inputWaveform = island != null ? island.inputWaveform(worldPosition) : Waveform.DC;
        this.inputFrequencyHz = island != null ? island.inputFrequencyHz(worldPosition) : 0.0;
        double usableVIn = acceptsInputFrequency(inputFrequencyHz) ? teleVIn : 0.0;
        double rawTarget = computeOutputVoltage(usableVIn);
        this.stagedOutputEmf = ConverterElement.stageEmf(rawTarget, tripped, usableVIn, maxVin);
        this.outputVoltageEmf = stagedOutputEmf;
        double eff = getEfficiency();
        this.stagedInputDemandWatts = ConverterElement.stageDemandWatts(
            telePOut, eff, tripped, usableVIn);
        updateShortCircuit(world);

        updateKernelThermal(prevDemandWatts, telePOut, getRatedEfficiency(),
            island != null ? island.ambientC(worldPosition) : AMBIENT_TEMPERATURE_C);

        if (tripGraceTicks > 0) {
            tripGraceTicks--;
        }
        double maxOut = Math.max(0.0, getMaxOutputCurrent());
        if (shorted && isPassive()) {
            maxOut *= PASSIVE_SHORT_MULTIPLE; // Nothing inside holds the current back.
        }
        // Output current foldback (hiccup, non-latching): when the previous-tick
        // output current exceeds the rating, sag the staged EMF so the next solve
        // is current-limited instead of latching a permanent trip. Recovers
        // automatically once the overload clears (cable churn, hot-swap, inrush).
        // Gated on a formed rail: while the bus is dead the cap would pin the
        // EMF a fraction of a volt above zero-volt telemetry and the bus could
        // never bootstrap (foldback trap); an unformed rail stages raw target.
        if (!tripped && maxOut > 0.0 && teleVOut > DEAD_RAIL_VOLTAGE && teleIOut > maxOut) {
            double currentLimitEmf = Math.max(0.0, teleVOut)
                + maxOut * getOutputSourceResistance();
            if (stagedOutputEmf > currentLimitEmf) {
                stagedOutputEmf = currentLimitEmf;
                outputVoltageEmf = stagedOutputEmf;
            }
        }
        // UVLO is a non-latching brownout: output staging already gates on the
        // input rail (stageEmf/computeOutputVoltage return 0 below minVin) and the
        // reported state drops to BROWNOUT/OFF, so the rail recovers by itself.
        // Only overtemperature latches a trip.
        boolean next = ConverterElement.tripNext(tripped, temperatureCelsius,
            false, false, false);
        if (next != tripped) {
            tripped = next;
            setChanged();
            if (shorted && isPassive()) {
                ShortCircuitEffects.burnOut(world, this);
            }
        }
        updateKernelReportedState(usableVIn, minVin, maxVin);
        updateLoop();
    }

    protected final void updateLoop() {
        if (this instanceof LoopingDevice && LoopingDevice.isDue(this)) {
            int nextLevel = workingLoopLevel();
            if (nextLevel != loopLevel) {
                loopLevel = nextLevel;
                LoopingDevice.send(this);
            }
        }
    }

    /** Whether the device works backwards and charges the battery on its input. */
    public boolean isCharging() {
        return false;
    }

    /** Heat of a mode of work the base knows nothing about. */
    protected double extraLossWatts() {
        return 0.0;
    }

    /** What the server wants the loop of a {@link LoopingDevice} to play at. */
    protected int workingLoopLevel() {
        return 0;
    }

    public int loopLevel() {
        return loopLevel;
    }

    protected final double loadShare() {
        double rated = getMaxOutputCurrent() * getNominalOutputVoltage();
        return rated > 0.0 ? getOutputPowerWatts() / rated : 0.0;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Copper or diodes only: a short passes through to the supply and burns the device. */
    protected boolean isPassive() {
        return false;
    }

    private void updateShortCircuit(ServerLevel world) {
        double rated = Math.max(0.0, getMaxOutputCurrent());
        ((ConverterElement) getElement()).setShortLimit(rated, isPassive() ? PASSIVE_SHORT_MULTIPLE : ELECTRONIC_SHORT_MULTIPLE);
        if (shortPause > 0) {
            shortPause--;
            stagedOutputEmf = 0.0;
            outputVoltageEmf = 0.0;
            return;
        }
        if (tripped || !ShortCircuit.across(actualOutputVoltage, outputCurrentAmps, getNominalOutputVoltage(), rated)) {
            shortTicks = 0;
            // The first solve after a pause tells whether the short is gone.
            shorted &= tripped || !(actualOutputVoltage > DEAD_RAIL_VOLTAGE);
            return;
        }
        if (shortTicks++ == 0 && !shorted) {
            ShortCircuitEffects.spark(world, worldPosition);
        }
        if (isPassive()) {
            shorted = true;
            stagedInputDemandWatts = stagedOutputEmf * outputCurrentAmps + ConverterElement.IDLE_DRAW_WATTS;
        } else if (shortTicks >= ShortCircuit.CONFIRM_TICKS) {
            shorted = true;
            shortTicks = 0;
            shortPause = SHORT_PAUSE_TICKS;
            stagedOutputEmf = 0.0;
            outputVoltageEmf = 0.0;
        }
    }

    public boolean isShorted() {
        return shorted;
    }

    private void updateKernelThermal(double prevDemandWatts, double telePOutWatts, double efficiency,
                                     double ambientC) {
        double delivered = Double.isFinite(telePOutWatts) ? Math.max(0.0, telePOutWatts) : 0.0;
        double lossWatts = Math.max(0.0, Math.max(0.0, prevDemandWatts) - delivered) + extraLossWatts();
        double deltaAboveAmbient = temperatureCelsius - ambientC;

        double ratedPower = Math.max(MIN_RATED_POWER_W, getMaxOutputCurrent() * getNominalOutputVoltage());
        double eff = Double.isFinite(efficiency) ? efficiency : MIN_EFFICIENCY_FLOOR;
        eff = Math.max(MIN_EFFICIENCY_FLOOR, eff);
        double ratedFullLoss = (ratedPower * (1.0 - eff)) / eff;
        double baseCoolingCoeff = Math.max(MIN_BASE_COOLING_COEFF, ratedFullLoss / COOLING_COEFF_DIVISOR);

        double fanMultiplier = 1.0;
        if (temperatureCelsius > FAN_ONSET_TEMPERATURE_C) {
            fanMultiplier = 1.0 + Math.min(FAN_MAX_BONUS, (temperatureCelsius - FAN_ONSET_TEMPERATURE_C) / FAN_RAMP_RANGE_C);
        }

        double coolingWatts = baseCoolingCoeff * fanMultiplier * deltaAboveAmbient;
        double heatCapacity = Math.max(MIN_HEAT_CAPACITY, ratedPower * HEAT_CAPACITY_FACTOR);
        double deltaTemp = ((lossWatts - coolingWatts) / heatCapacity) * TICK_DELTA_SECONDS;
        this.temperatureCelsius += deltaTemp;
    }

    private void updateKernelReportedState(double teleVIn, double minVin, double maxVin) {
        if (tripped || !(teleVIn > ConverterElement.DEAD_RAIL_VOLTS)) {
            reportedState = ElectricalState.OFF;
        } else if (Double.isFinite(maxVin) && teleVIn > maxVin * ConverterElement.OVERVOLTAGE_MARGIN) {
            reportedState = ElectricalState.SURGE;
        } else if (teleVIn < minVin) {
            reportedState = ElectricalState.BROWNOUT;
        } else {
            reportedState = ElectricalState.NOMINAL;
        }
    }

    public void writeStateData(CompoundTag view) {
        ConverterElement.writeNbt(view, tripped);
    }

    public void readStateData(CompoundTag view) {
        ConverterElement.assignState(stateArray, ConverterElement.readNbtState(view));
        this.tripped = ConverterElement.readNbtBlown(view);
    }

    public ElectricalState getElectricalState() {
        return reportedState;
    }

    public void setElectricalState(ElectricalState state) {
        // Managed by internal state transitions
    }

    public abstract double getEfficiency();

    /** Efficiency at present, for the window. */
    protected double shownEfficiency() {
        return getEfficiency();
    }

    /** Efficiency the cooling is designed for; losses beyond it make the device run hotter. */
    protected double getRatedEfficiency() {
        return getEfficiency();
    }

    public abstract double getMinInputVoltage();
    public abstract double getMaxInputVoltage();
    public abstract double getMaxOutputCurrent();
    public abstract double getNominalOutputVoltage();
    public abstract boolean isGridTie();
    public abstract double getTotalHarmonicDistortion();

    public double getTargetOutputVoltage() {
        return targetOutputVoltage;
    }

    public void setTargetOutputVoltage(double target) {
        this.targetOutputVoltage = target;
        setChanged();
    }

    public double getInputVoltage() {
        return inputVoltage;
    }

    public double getInputPowerWatts() {
        return inputPowerWatts;
    }

    public double getOutputVoltage() {
        return actualOutputVoltage > 0.1 ? actualOutputVoltage : outputVoltageEmf;
    }

    public double getOutputCurrentAmps() {
        return outputCurrentAmps;
    }

    public double getOutputPowerWatts() {
        return outputPowerWatts;
    }

    public double getTemperatureCelsius() {
        return temperatureCelsius;
    }

    public boolean isTripped() {
        return tripped;
    }

    @Override
    public void onFrequencyClash() {
        this.tripped = true;
        setChanged();
    }

    public void resetTrip() {
        this.tripped = false;
        this.tripGraceTicks = DEFAULT_TRIP_GRACE_TICKS;
        this.lastDemandWatts = UNINITIALIZED_DEMAND_WATTS;
        setChanged();
    }


    /**
     * Shared by {@link #calculateAvailableOutputCurrent}:
     * full authority (1.0) above 110% of minVin, linearly ramping down to {@link #MIN_THROTTLE} as
     * the input rail approaches its cutoff.
     */
    private double computeThrottleFactor(double minVin) {
        double throttleVin = minVin * THROTTLE_ONSET_MARGIN;
        if (inputVoltage >= throttleVin) {
            return 1.0;
        }
        return Math.clamp((inputVoltage - minVin) / Math.max(0.1, throttleVin - minVin), MIN_THROTTLE, 1.0);
    }



    // ---------------------------------------------------------------------
    // Subclass hooks
    // ---------------------------------------------------------------------

    /**
     * Subclasses calculate regulated output EMF based on conversion topology.
     */
    protected abstract double computeOutputVoltage(double inputVoltage);

    /**
     * Calculates input power demand in Watts.
     */
    protected double calculateInputPowerDemand() {
        if (tripped || inputVoltage <= DEAD_RAIL_VOLTAGE) {
            return 0.0;
        }
        double eta = Math.max(MIN_EFFICIENCY_FLOOR, getEfficiency());
        return (outputPowerWatts / eta) + IDLE_DRAW_WATTS;
    }

    /**
     * Calculates available output current in Amperes.
     */
    protected double calculateAvailableOutputCurrent() {
        if (tripped || inputVoltage <= DEAD_RAIL_VOLTAGE) return 0.0;
        double rated = Math.max(0.0, getMaxOutputCurrent());
        double throttle = computeThrottleFactor(getMinInputVoltage());
        return rated * throttle;
    }

    // ==================== Serialization ====================

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        this.targetOutputVoltage = NbtAccess.getDouble(view, "target_voltage", DEFAULT_TARGET_OUTPUT_VOLTAGE);
        this.temperatureCelsius = NbtAccess.getDouble(view, "temperature", DEFAULT_TEMPERATURE_C);
        this.tripped = NbtAccess.getBoolean(view, "tripped", false);
        this.loopLevel = view.getInt("loop_level");
        this.tripGraceTicks = DEFAULT_TRIP_GRACE_TICKS;
        this.lastDemandWatts = UNINITIALIZED_DEMAND_WATTS;
        this.reportedState = ElectricalState.OFF;
        readStateData(view);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        view.putDouble("target_voltage", this.targetOutputVoltage);
        view.putDouble("temperature", this.temperatureCelsius);
        view.putBoolean("tripped", this.tripped);
        view.putInt("loop_level", loopLevel);
        writeStateData(view);
    }
}