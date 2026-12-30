package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.minecraft.world.MenuProvider;
import com.ostapyrih.voltcraft.util.NbtAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.screen.handler.EuConverterScreenHandler;
import com.ostapyrih.voltcraft.simulation.electrical.ConverterElement;
import com.ostapyrih.voltcraft.simulation.conversion.EuConverterLogic;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 230 V AC to FE rotary energy bridge (100 W at the output is 1 FE/t, 5 % is lost).
 * Grid-side input draws staged demand; the output pair stays reserved open because
 * energy leaves through the NeoForge energy capability. Reuses the shared converter element.
 */
public class EuConverterBlockEntity extends BlockEntity implements KernelAttachedBlock, MenuProvider {

    public static final double NOMINAL_VOLTAGE = EuConverterLogic.NOMINAL_VOLTAGE;
    public static final double MIN_OPERATING_VOLTAGE = EuConverterLogic.MIN_OPERATING_VOLTAGE;
    public static final double MAX_OPERATING_VOLTAGE = EuConverterLogic.MAX_OPERATING_VOLTAGE;
    public static final double MIN_AC_FREQUENCY_HZ = EuConverterLogic.MIN_AC_FREQUENCY_HZ;
    public static final double WATTS_PER_EU_TICK = EuConverterLogic.WATTS_PER_EU_TICK;

    public final EuConverterLogic logic;
    public final BridgeEnergyBuffer energyStorage;

    protected final ContainerData propertyDelegate = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case EuConverterScreenHandler.PROP_INPUT_VOLTAGE_X10 -> (int) Math.round(logic.getInputVoltage() * 10.0);
                case EuConverterScreenHandler.PROP_INPUT_CURRENT_X100 -> (int) Math.round(logic.getInputCurrentAmps() * 100.0);
                case EuConverterScreenHandler.PROP_INPUT_POWER_X10 -> (int) Math.round(logic.getInputPowerWatts() * 10.0);
                case EuConverterScreenHandler.PROP_INPUT_FREQ_X10 -> (int) Math.round(logic.getInputFrequency() * 10.0);
                case EuConverterScreenHandler.PROP_EU_STORED_LOW -> EuConverterScreenHandler.packLow(energyStorage.amount);
                case EuConverterScreenHandler.PROP_EU_STORED_HIGH -> EuConverterScreenHandler.packHigh(energyStorage.amount);
                case EuConverterScreenHandler.PROP_EU_CAPACITY_LOW -> EuConverterScreenHandler.packLow(energyStorage.capacity);
                case EuConverterScreenHandler.PROP_EU_CAPACITY_HIGH -> EuConverterScreenHandler.packHigh(energyStorage.capacity);
                case EuConverterScreenHandler.PROP_EU_RATE_X10 -> (int) Math.round(logic.getCurrentEuOutputRate() * 10.0);
                case EuConverterScreenHandler.PROP_TEMPERATURE_X10 -> (int) Math.round(logic.getTemperatureCelsius() * 10.0);
                case EuConverterScreenHandler.PROP_STATE_ORDINAL -> logic.getElectricalState().ordinal();
                case EuConverterScreenHandler.PROP_FLAGS -> {
                    int flags = 0;
                    if (logic.isTripped()) flags |= 1;
                    if (logic.isAcOperatingValid()) flags |= 2;
                    if (logic.isOverheated()) flags |= 4;
                    yield flags;
                }
                case EuConverterScreenHandler.PROP_LOSS_X10 -> (int) Math.round(logic.getLossWatts() * 10.0);
                case EuConverterScreenHandler.PROP_TOTAL_EU_LOW -> EuConverterScreenHandler.packLow(logic.getTotalEuGenerated());
                case EuConverterScreenHandler.PROP_TOTAL_EU_HIGH -> EuConverterScreenHandler.packHigh(logic.getTotalEuGenerated());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == EuConverterScreenHandler.PROP_FLAGS) {
                if ((value & 1) == 0 && logic.isTripped()) {
                    resetTrip();
                }
            }
        }

        @Override
        public int getCount() {
            return EuConverterScreenHandler.PROPERTY_COUNT;
        }
    };

    public EuConverterBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.EU_CONVERTER_BLOCK_ENTITY, pos, state);
        this.logic = new EuConverterLogic(pos);
        this.energyStorage = new BridgeEnergyBuffer(
            EuConverterLogic.DEFAULT_CAPACITY, EuConverterLogic.MAX_EXTRACT_RATE, this::onEnergyExtracted);
    }

    /** Pushed out by the bridge or pulled by a machine, both count. */
    private void onEnergyExtracted(long fe) {
        extractedEu += fe;
        logic.setStoredEu(energyStorage.amount);
        setChanged();
    }

    public Direction getInputPortDirection() {
        if (getBlockState().hasProperty(EuConverterBlock.FACING)) {
            return getBlockState().getValue(EuConverterBlock.FACING).getOpposite();
        }
        return Direction.NORTH;
    }

    @Nullable
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        // Rear side is the 230V AC input; all other sides expose FE storage.
        if (side != null && side == getInputPortDirection()) {
            return null;
        }
        return this.energyStorage;
    }

    public boolean isAcOperatingValid() {
        return logic.isAcOperatingValid();
    }

    public boolean isTripped() {
        return logic.isTripped();
    }

    public void resetTrip() {
        logic.resetTrip();
        setChanged();
    }

    public ElectricalState getElectricalState() {
        return logic.getElectricalState();
    }

    private final double[] kernelState =
        ConverterElement.newStateArray();
    private final double[] telemetryCell =
        new double[ConverterElement.TELE_LEN];
    private double stagedInputDemandWatts = 0.0;
    /** FE moved out through the energy capability on the last vanilla tick; consumed by demand staging. */
    private long lastMovedEu = 0L;
    /** The same, counted since that tick. */
    private long extractedEu = 0L;
    private final ElectricalElement element =
        new ConverterElement(
            this::isTripped, this::getStagedInputDemandWatts, () -> 0.0,
            () -> NOMINAL_VOLTAGE, telemetryCell);

    private double getStagedInputDemandWatts() {
        return stagedInputDemandWatts;
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.LIVE, TerminalRole.NEUTRAL, TerminalRole.ENERGY, TerminalRole.ENERGY};
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        Direction facing = readFacing();
        return new BlockPos[]{worldPosition.relative(facing.getOpposite()), worldPosition.relative(facing.getOpposite()),
            worldPosition.relative(facing), worldPosition.relative(facing.getClockWise())};
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, EuConverterBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return ConverterElement.snapshotState(kernelState);
    }

    @Override
    public void setStateArray(double[] state) {
        ConverterElement.assignState(kernelState, state);
    }

    @Override
    public boolean isActiveSource() {
        // The output pair is reserved open: this bridge never sources the grid.
        return false;
    }

    @Override
    public boolean isACSource() {
        // No grid output waveform: the output pair is reserved open.
        return ConverterElement.isACOutput(getTypeKind());
    }

    public int getTypeKind() {
        return ConverterElement.TYPE_KIND_EU;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        // Measurement seam: feed the previously solved input operating point
        // into the bridge logic (AC window check, EU conversion bookkeeping,
        // charge-demand update, thermal), then stage demand for the next solve.
        // The demand the stamp drew last tick is the delivered input power.
        double teleVIn = telemetryCell[ConverterElement.TELE_V_IN];
        double prevDemand = stagedInputDemandWatts;
        double inPower = teleVIn > ConverterElement.DEAD_RAIL_VOLTS ? prevDemand : 0.0;
        double inCurrent = teleVIn > 1.0 ? inPower / teleVIn : 0.0;
        logic.onPowerReceived(teleVIn, inCurrent, GridConstants.DT, resolveInputFrequencyHz(world));
        logic.updatePowerDemand(lastMovedEu);
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        logic.updateThermal(GridConstants.DT, island != null ? island.ambientC(worldPosition) : GridConstants.AMBIENT_C);
        // Single source of truth for stored energy is the energy buffer: move
        // what conversion produced this tick into the buffer (capacity
        // clamped; overgeneration past a full buffer is lost as heat, which
        // updateThermal above already booked). Without this the logic counter
        // is clobbered back to the buffer level on every vanilla tick, so the
        // buffer never fills, demand never tapers, and the bridge cooks.
        long converted = logic.getStoredEu() - energyStorage.amount;
        if (converted > 0) {
            long space = energyStorage.capacity - energyStorage.amount;
            long moved = Math.min(converted, Math.max(0L, space));
            energyStorage.amount += moved;
            setChanged();
        }
        logic.setStoredEu(energyStorage.amount);
        double base = logic.getNominalPowerDemand();
        if (!Double.isFinite(base) || base < 0.0) {
            base = 0.0;
        }
        this.stagedInputDemandWatts = (logic.isTripped()
            || !(teleVIn > ConverterElement.DEAD_RAIL_VOLTS))
            ? 0.0 : base;
    }

    /** Input feed frequency; an unknown island (or null world) reads as DC, which the bridge rejects. */
    private double resolveInputFrequencyHz(ServerLevel world) {
        IslandContext island = world != null ? GridManager.get(world).getIslandOf(this) : null;
        return island != null ? island.inputFrequencyHz(worldPosition) : 0.0;
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (isTripped()) {
            return DeviceFault.TRIPPED;
        }
        if (frequencyHz <= 0.0) {
            return DeviceFault.WRONG_CURRENT;
        }
        return switch (getElectricalState()) {
            case BROWNOUT -> DeviceFault.UNDERVOLTAGE;
            case SURGE -> DeviceFault.OVERVOLTAGE;
            default -> DeviceFault.NONE;
        };
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    public void setElectricalState(ElectricalState state) {
        logic.setElectricalState(state);
    }

    public boolean isInputPort(Direction side) {
        return side == getInputPortDirection();
    }

    public boolean isOutputPort(Direction side) {
        return false;
    }

    public double getEfficiency() {
        return EuConverterLogic.EFFICIENCY;
    }

    public double getTargetOutputVoltage() {
        return NOMINAL_VOLTAGE;
    }

    public double getInputVoltage() {
        return logic.getInputVoltage();
    }

    public double getInputCurrentAmps() {
        return logic.getInputCurrentAmps();
    }

    public double getInputPowerWatts() {
        return logic.getInputPowerWatts();
    }

    public double getInputFrequency() {
        return logic.getInputFrequency();
    }

    public double getCurrentEuOutputRate() {
        return logic.getCurrentEuOutputRate();
    }

    public long getTotalEuGenerated() {
        return logic.getTotalEuGenerated();
    }

    public double getTemperatureCelsius() {
        return logic.getTemperatureCelsius();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.voltcraft.converter_eu");
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        return new EuConverterScreenHandler(syncId, playerInventory, this.worldPosition, this.propertyDelegate);
    }

    public void tick(ServerLevel world) {
        Direction inDir = getInputPortDirection();

        for (Direction dir : Direction.values()) {
            if (dir == inDir) continue;
            BlockPos targetPos = worldPosition.relative(dir);
            IEnergyStorage target = world.getCapability(Capabilities.EnergyStorage.BLOCK, targetPos, dir.getOpposite());
            if (target != null && target.canReceive()) {
                int offered = energyStorage.extractEnergy(Integer.MAX_VALUE, true);
                int accepted = target.receiveEnergy(offered, false);
                energyStorage.extractEnergy(accepted, false);
            }
        }

        logic.setStoredEu(this.energyStorage.amount);
        // World interaction only: the electrical discrete update (demand,
        // thermal, conversion bookkeeping) runs in tickElectrical, which owns
        // the measurement seam. Hand over this tick's transfer volume.
        lastMovedEu = extractedEu;
        extractedEu = 0L;
    }

    // ==================== Serialization ====================\

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        this.energyStorage.amount = Math.min(energyStorage.capacity, NbtAccess.getLong(view, "stored_eu", 0L));
        this.logic.setStoredEu(this.energyStorage.amount);
        this.logic.setTotalEuGenerated(NbtAccess.getLong(view, "total_eu", 0L));
        this.logic.setTemperatureCelsius(NbtAccess.getDouble(view, "temperature", 20.0));
        this.logic.setTripped(NbtAccess.getBoolean(view, "tripped", false));
        this.logic.setOverheated(NbtAccess.getBoolean(view, "overheated", false));
        ConverterElement.assignState(
            kernelState, ConverterElement.readNbtState(view));
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        view.putLong("stored_eu", this.energyStorage.amount);
        view.putLong("total_eu", this.logic.getTotalEuGenerated());
        view.putDouble("temperature", this.logic.getTemperatureCelsius());
        view.putBoolean("tripped", this.logic.isTripped());
        view.putBoolean("overheated", this.logic.isOverheated());
        ConverterElement.writeNbt(view, logic.isTripped());
    }
}
