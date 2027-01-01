package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.generation.Motion;
import com.ostapyrih.voltcraft.block.entity.storage.BankView;
import com.ostapyrih.voltcraft.block.entity.storage.StorageBank;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.sound.LoopingDevice;
import com.ostapyrih.voltcraft.simulation.electrical.ShortCircuit;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import java.util.List;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.block.conversion.InverterBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.conversion.InverterType;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;

/**
 * Block entity for DC-AC inverters (modified-sine, pure-sine, grid-tie, hybrid).
 * Overload protection latches TRIPPED with a cooldown before auto-retry.
 */
public class InverterBlockEntity extends AbstractPowerConverterBlockEntity implements LoopingDevice, OutletHost, Motion.Moving {
    private static final double FAN_LOAD_SHARE = 0.1;


    private static final int OVERLOAD_GRACE_TICKS = 60;
    private static final int TRIP_COOLDOWN_TICKS = 200;
    private static final double SEVERE_SAG_FRACTION = 0.10;
    private static final double MILD_SAG_FRACTION = 0.03;
    private static final double AT_CAP_CURRENT_FRACTION = 0.98;

    private static final double LOW_BATTERY_V_12 = 10.5;
    private static final double LOW_BATTERY_V_24 = 21.0;
    private static final double LOW_BATTERY_V_48 = 42.0;

    private final InverterType inverterType;
    /** Grid codes let an inverter work between 85% and 115% of the nominal voltage. */
    private static final double MIN_GRID_SHARE = 0.85;
    private static final double MAX_GRID_SHARE = 1.15;
    /** An inverter watches the grid before it joins it. Real ones take five minutes; this is shorter to keep the wait bearable. */
    private static final int RECONNECT_TICKS = 84;
    /** How far above the line the current source aims; bounds the voltage should the grid vanish within a tick. */
    private static final double FOLLOW_OVERVOLTAGE = 0.05;
    /** A solar module gives most power near four fifths of its open voltage. */
    private static final double POWER_POINT_SHARE = 0.8;

    /** Another source holds the voltage of the line on the output. */
    private boolean gridPresent;
    private int reconnectTicks = RECONNECT_TICKS;
    private double feedWatts;
    /** Feeding power the input has proven to give. */
    private double feedLimitWatts;
    private double openInputVolts;

    /** What a hybrid of this size puts into its battery at most. */
    public static final double CHARGE_MAX_AMPS = 100.0;
    public static final double CHARGE_EFFICIENCY = 0.93;
    /** Soft start, so that a generator can follow. */
    private static final double CHARGE_AMPS_PER_TICK = 1.0;
    private double chargeLimitAmps;
    private double chargeAmps;
    private double chargeLineWatts;
    private double chargeWireLoss;
    private boolean charging;
    private boolean floating;

    private double nominalInputVoltage = 48.0;
    /** Long enough not to follow a voltage that only passes by while wires are laid. */
    private static final int BANK_FOUND_TICKS = 20;
    private int otherBankTicks;

    // --- Protection state ---
    private boolean inverterTripped = false;
    private int overloadTicks = 0;
    private int cooldownTicks = 0;

    private final OutletBank outlets;
    private final Motion motion = new Motion();
    private boolean running;

    public InverterBlockEntity(BlockPos pos, BlockState state, InverterType inverterType) {
        super(VoltcraftBlockEntityTypes.INVERTER_BLOCK_ENTITY, pos, state);
        this.inverterType = inverterType;
        this.outlets = new OutletBank(this, inverterType.getOutlets());
        this.targetOutputVoltage = inverterType.getNominalOutputVoltage();
    }

    public InverterBlockEntity(BlockPos pos, BlockState state) {
        this(
            pos,
            state,
            state.getBlock() instanceof InverterBlock ib ? ib.getInverterType() : InverterType.PURE_SINE
        );
    }

    public InverterType getInverterType() {
        return inverterType;
    }

    @Override
    public double getNominalInputVoltage() {
        return nominalInputVoltage;
    }

    @Override
    public void setNominalInputVoltage(double voltage) {
        super.setNominalInputVoltage(voltage);
        if (voltage <= 15.0) {
            this.nominalInputVoltage = 12.0;
        } else if (voltage <= 30.0) {
            this.nominalInputVoltage = 24.0;
        } else {
            this.nominalInputVoltage = 48.0;
        }
        setChanged();
    }

    @Override
    public void resetTrip() {
        super.resetTrip();
        this.inverterTripped = false;
        this.overloadTicks = 0;
        this.cooldownTicks = 0;
        this.reconnectTicks = RECONNECT_TICKS;
    }

    @Override
    public boolean isTripped() {
        return super.isTripped() || inverterTripped;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        super.doTickElectrical(world);
        findBank();
        updateKernelInverterProtection();
        if (inverterType.isGridTie()) {
            followGrid(world);
        }
        if (inverterType.hasAutomaticTransferSwitch()) {
            chargeFromGrid(world);
        }
        boolean on = outputVoltageEmf > 1.0 || gridPresent && inverterType.hasAutomaticTransferSwitch();
        if (on != running && world != null) {
            running = on;
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether the fan turns; known to the client too. */
    public boolean isRunning() {
        return running;
    }

    @Override
    public Motion motion() {
        return motion;
    }

    /**
     * A grid-tie inverter only pushes current into a line somebody else keeps alive, and stops at once
     * when that ends. The hybrid stands by while there is a grid and carries the line by itself without one.
     */
    private void followGrid(ServerLevel world) {
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        List<KernelAttachedBlock> grid = island == null ? List.of() : island.gridAtOutputOf(worldPosition).stream()
            .filter(source -> !(inverterType.hasAutomaticTransferSwitch() && isHybrid(source))).toList();
        gridPresent = !grid.isEmpty();
        if (inverterType.hasAutomaticTransferSwitch()) {
            if (gridPresent) {
                stagedOutputEmf = 0.0;
                outputVoltageEmf = 0.0;
                // The angle of the line is not its own, so the plain RMS value counts.
                actualOutputVoltage = ((ConverterElement) getElement()).outputMagnitude();
            }
            return;
        }
        ConverterElement output = (ConverterElement) getElement();
        double volts = output.outputMagnitude();
        boolean healthy = gridPresent && !isTripped() && acceptsInputFrequency(inputFrequencyHz)
            && volts > MIN_GRID_SHARE * targetOutputVoltage && volts < MAX_GRID_SHARE * targetOutputVoltage;
        reconnectTicks = healthy ? Math.max(0, reconnectTicks - 1) : RECONNECT_TICKS;
        updateFeedLimit();
        if (healthy && reconnectTicks == 0) {
            double spare = grid.stream().mapToDouble(KernelAttachedBlock::spareLoadWatts).sum();
            int sharing = Math.max(1, island.followersAtOutputOf(worldPosition).size());
            feedWatts = Math.clamp(feedWatts + 0.5 * spare / sharing, 0.0, feedLimitWatts);
        } else {
            feedWatts = 0.0;
        }
        if (feedWatts > 1.0) {
            stagedOutputEmf = volts * (1.0 + FOLLOW_OVERVOLTAGE);
            output.setFollowOhms(FOLLOW_OVERVOLTAGE * volts * volts / feedWatts);
        } else {
            stagedOutputEmf = 0.0;
        }
        outputVoltageEmf = stagedOutputEmf;
    }

    /**
     * With a grid on the line the hybrid turns round and charges its battery: full current, then the full voltage
     * of the pack, then float. It takes only what the source has left over from the house.
     */
    private void chargeFromGrid(ServerLevel world) {
        ConverterElement element = (ConverterElement) getElement();
        chargeAmps = charging ? Math.max(0.0, element.chargeAmps()) : 0.0;
        double line = element.outputMagnitude();
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        boolean healthy = gridPresent && island != null && !tripped
            && line > MIN_GRID_SHARE * targetOutputVoltage && line < MAX_GRID_SHARE * targetOutputVoltage;
        BankView bank = healthy ? bank(island) : new BankView();
        if (bank.isEmpty() || inputVoltage < 0.0 || bank.fullVolts() > getMaxInputVoltage()) {
            element.setCharging(0.0, 0.0);
            charging = false;
            floating = false;
            chargeLimitAmps = chargeWireLoss = chargeLineWatts = 0.0;
            return;
        }
        floating = bank.charge() >= BankView.FULL || floating && bank.charge() >= BankView.RECHARGE;
        boolean atLimit = charging && chargeAmps > 0.98 * chargeLimitAmps;
        if (floating) {
            chargeWireLoss = 0.0;
        } else if (!atLimit) {
            chargeWireLoss = bank.wireLoss(chargeWireLoss);
        }
        double battery = Math.max(1.0, inputVoltage);
        List<KernelAttachedBlock> grid = island.gridAtOutputOf(worldPosition);
        double headroom = grid.stream().filter(source -> !isHybrid(source)).mapToDouble(KernelAttachedBlock::headroomWatts).sum()
            * CHARGE_EFFICIENCY / battery;
        // An overloaded source gets its relief at once, a free one is loaded softly.
        chargeLimitAmps = Math.clamp(Math.min(chargeLimitAmps, chargeAmps + CHARGE_AMPS_PER_TICK)
            + Math.min(CHARGE_AMPS_PER_TICK, headroom < 0.0 ? headroom : 0.5 * headroom), 0.0, CHARGE_MAX_AMPS);
        double target = (floating ? bank.floatVolts() : bank.fullVolts()) + chargeWireLoss;
        // Aims past the voltage of the last tick by what drives the allowed current through its own resistance.
        double emf = Math.min(target, battery + chargeLimitAmps * ConverterElement.CHARGE_R_OHM);
        chargeLineWatts = battery * chargeAmps / CHARGE_EFFICIENCY;
        element.setCharging(emf, chargeLineWatts);
        charging = true;
        inputCurrentAmps = chargeAmps;
        inputPowerWatts = battery * chargeAmps;
        outputPowerWatts = chargeLineWatts;
        outputCurrentAmps = chargeLineWatts / line;
    }

    private BankView bank(IslandContext island) {
        BankView view = new BankView();
        for (KernelAttachedBlock block : island.blocksInInputCircuit(worldPosition)) {
            if (block instanceof StorageBank bank && bank.getNominalPackVoltage() > 0.0) {
                view.add(bank, bank.stackedOn(inputVoltage, 1));
            }
        }
        return view;
    }

    @Override
    public boolean isCharging() {
        return charging && chargeAmps > 0.05;
    }

    /** Current into the battery in amperes. */
    public double getChargeAmps() {
        return chargeAmps;
    }

    @Override
    protected double shownEfficiency() {
        return isCharging() ? CHARGE_EFFICIENCY : getEfficiency();
    }

    @Override
    protected double extraLossWatts() {
        return charging ? chargeLineWatts * (1.0 - CHARGE_EFFICIENCY) : 0.0;
    }

    private static boolean isHybrid(KernelAttachedBlock source) {
        return source instanceof InverterBlockEntity other && other.inverterType.hasAutomaticTransferSwitch();
    }

    /** Raises the power until the input sags to the best working point of a solar module. */
    private void updateFeedLimit() {
        openInputVolts = Math.max(inputVoltage, openInputVolts * 0.9995);
        double hold = Math.max(getLowBatteryCutoff() * 1.05, POWER_POINT_SHARE * openInputVolts);
        double rated = inverterType.getMaxPowerWatts();
        feedLimitWatts = inputVoltage > hold ? Math.min(rated, feedLimitWatts + 0.02 * rated)
            : Math.min(feedLimitWatts, Math.max(feedWatts, 0.0)) * 0.85;
    }

    /** Whether a grid-tie inverter gives current, or a hybrid leaves the line to the grid. */
    public boolean isGridPresent() {
        return gridPresent;
    }

    @Override
    public boolean isGridForming() {
        return !inverterType.isGridTie() || inverterType.hasAutomaticTransferSwitch();
    }

    @Override
    public boolean ownsPhase() {
        return isGridForming();
    }

    @Override
    public double outputPhaseRadians() {
        return ((ConverterElement) getElement()).outputPhaseRadians();
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        DeviceFault own = super.fault(volts, frequencyHz);
        return own == DeviceFault.NONE && !isGridForming() && !gridPresent ? DeviceFault.NO_GRID : own;
    }

    @Override
    public boolean acceptsInputFrequency(double frequencyHz) {
        return frequencyHz <= 0.001; // DC only
    }

    @Override
    public double getOutputFrequency() {
        return GridConstants.AC_FREQUENCY_HZ;
    }

    @Override
    public boolean isOutputConfigurable() {
        return true;
    }

    @Override
    public int getTypeKind() {
        return 1;
    }

    @Override
    public boolean isACSource() {
        return ConverterElement.isACOutput(getTypeKind());
    }

    @Override
    public boolean isActiveSource() {
        return ConverterElement.isActiveSource(isTripped(), stagedOutputEmf);
    }

    /** Whether the inverter sees by itself if its battery is one of 12, 24 or 48 V. Behind a grid-tie one are solar panels, whose voltage wanders. */
    @Override
    public boolean findsBankItself() {
        return isGridForming();
    }

    private void findBank() {
        double found = inputVoltage >= 10.0 && inputVoltage <= 16.5 ? 12.0
            : inputVoltage >= 20.0 && inputVoltage <= 33.0 ? 24.0
            : inputVoltage >= 40.0 && inputVoltage <= 66.0 ? 48.0 : nominalInputVoltage;
        if (!findsBankItself() || found == nominalInputVoltage) {
            otherBankTicks = 0;
        } else if (++otherBankTicks >= BANK_FOUND_TICKS) {
            otherBankTicks = 0;
            setNominalInputVoltage(found);
            inverterTripped = false;
            overloadTicks = 0;
            cooldownTicks = 0;
        }
    }

    private void updateKernelInverterProtection() {
        if (inverterTripped) {
            if (cooldownTicks > 0) {
                cooldownTicks--;
            } else {
                inverterTripped = false;
                overloadTicks = 0;
                shorted = false;
            }
            return;
        }

        if (isLowBattery()) {
            inverterTripped = true;
            cooldownTicks = TRIP_COOLDOWN_TICKS;
            overloadTicks = 0;
            return;
        }

        double ratedCurrent = getMaxOutputCurrent();
        if (gridPresent || ratedCurrent <= 0.0 || targetOutputVoltage <= 1.0) {
            return;
        }

        if (outputCurrentAmps < ratedCurrent * AT_CAP_CURRENT_FRACTION) {
            overloadTicks = Math.max(0, overloadTicks - 2);
            return;
        }

        double voltageRatio = actualOutputVoltage / targetOutputVoltage;
        double sag = Math.max(0.0, 1.0 - voltageRatio);

        if (sag > SEVERE_SAG_FRACTION) {
            shorted = ShortCircuit.across(actualOutputVoltage, outputCurrentAmps, targetOutputVoltage, ratedCurrent);
            inverterTripped = true;
            cooldownTicks = TRIP_COOLDOWN_TICKS;
            overloadTicks = 0;
            return;
        }

        if (sag > MILD_SAG_FRACTION) {
            overloadTicks++;
            if (overloadTicks > OVERLOAD_GRACE_TICKS) {
                inverterTripped = true;
                cooldownTicks = TRIP_COOLDOWN_TICKS;
                overloadTicks = 0;
            }
        } else {
            overloadTicks = Math.max(0, overloadTicks - 2);
        }
    }

    @Override
    public double getEfficiency() {
        return inverterType.getEfficiency();
    }

    @Override
    public double getMinInputVoltage() {
        if (nominalInputVoltage <= 15.0) return 10.0;
        if (nominalInputVoltage <= 30.0) return 20.0;
        return 40.0;
    }

    @Override
    public double getMaxInputVoltage() {
        if (nominalInputVoltage <= 15.0) return 16.5;
        if (nominalInputVoltage <= 30.0) return 33.0;
        return 66.0;
    }

    @Override
    public double getMaxOutputCurrent() {
        return inverterType.getMaxPowerWatts() / Math.max(1.0, targetOutputVoltage);
    }

    @Override
    public double getNominalOutputVoltage() {
        return targetOutputVoltage;
    }

    @Override
    public boolean isGridTie() {
        return inverterType.isGridTie() && gridPresent;
    }

    @Override
    public Waveform outputWaveform() {
        return inverterType.getWaveform();
    }

    @Override
    public double getTotalHarmonicDistortion() {
        return inverterType.getTotalHarmonicDistortionPercent();
    }

    private boolean isLowBattery() {
        return inputVoltage > 1.0 && inputVoltage < getLowBatteryCutoff();
    }

    private double getLowBatteryCutoff() {
        if (nominalInputVoltage <= 15.0) return LOW_BATTERY_V_12;
        if (nominalInputVoltage <= 30.0) return LOW_BATTERY_V_24;
        return LOW_BATTERY_V_48;
    }

    @Override
    public ElectricalState getElectricalState() {
        if (inverterTripped) {
            return ElectricalState.OFF;
        }
        return super.getElectricalState();
    }

    @Override
    protected double computeOutputVoltage(double inputVoltage) {
        if (inverterTripped) {
            return 0.0;
        }
        return targetOutputVoltage;
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        outlets.load(view);
        this.running = view.getBoolean("running");
        this.nominalInputVoltage = NbtAccess.getDouble(view, "nominal_input_voltage", 48.0);
        this.inverterTripped = NbtAccess.getBoolean(view, "inverter_tripped", false);
        this.cooldownTicks = NbtAccess.getInt(view, "cooldown_ticks", 0);
        this.overloadTicks = NbtAccess.getInt(view, "overload_ticks", 0);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        outlets.save(view);
        view.putBoolean("running", running);
        view.putDouble("nominal_input_voltage", this.nominalInputVoltage);
        view.putBoolean("inverter_tripped", this.inverterTripped);
        view.putInt("cooldown_ticks", this.cooldownTicks);
        view.putInt("overload_ticks", this.overloadTicks);
    }

    /** Battery cables at the back, the line to the house on the right, sockets in the front. */
    @Override
    public BlockPos[] getTerminalPositions() {
        return Terminals.pairs(worldPosition, readFacing().getOpposite(), readFacing().getClockWise());
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.POSITIVE, TerminalRole.NEGATIVE, TerminalRole.LIVE, TerminalRole.NEUTRAL};
    }

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    @Override
    public Direction outletSide() {
        return readFacing();
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return DeviceAdapter.modelPoint(outletSide(),
            DeviceOutlines.socketAcross(outlet, outlets.size()), DeviceOutlines.SOCKET_HEIGHT, DeviceOutlines.INVERTER_FRONT);
    }

    @Override
    public int outletNode(int outlet, int pin) {
        return 2 + pin;
    }

    @Override
    public OutletHost outlets() {
        return this;
    }

    @Override
    public Loop loop() {
        return Loop.FAN;
    }

    /** The fan starts at a tenth of the rated load. */
    @Override
    protected int workingLoopLevel() {
        return loadShare() >= FAN_LOAD_SHARE ? LoopingDevice.level(loadShare()) : 0;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
