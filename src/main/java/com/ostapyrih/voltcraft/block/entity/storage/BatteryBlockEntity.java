package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.simulation.electrical.PackShortGuard;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.core.component.DataComponentMap;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;

/**
 * Stationary battery pack kernel adapter (BESS).
 * A closed BMS stamps a Thevenin source ({@code series * OCV} over
 * {@code cellR * series / parallel}); an open BMS stamps open circuit.
 * Kernel state is {@code [soc, temperatureC, health]} with hysteresis reclose.
 */
public class BatteryBlockEntity extends BlockEntity implements KernelAttachedBlock, StorageBank {



    private static final String KEY_AGED_AT = "aged_at";
    private static final int AGING_INTERVAL_TICKS = 100;

    private final BatteryChemistry chemistry;
    private final int seriesCount;
    private final int parallelCount;

    private final double[] stateArray = BatteryElement.newStateArray();
    private final double[] telemetryCell = new double[]{Double.NaN, Double.NaN};
    private boolean bmsOpen;
    public static final int LAMPS = 5;
    /** Lamps lit when the clients were last told; -1 when cut off by the protection. */
    private int toldLamps = Integer.MIN_VALUE;
    private final PackShortGuard shortGuard = new PackShortGuard();
    /** Game time up to which self-discharge is taken off; -1 before the first tick. */
    private long agedAt = -1L;

    private final ElectricalElement element;

    public BatteryBlockEntity(
        BlockEntityType<?> type,
        BlockPos pos,
        BlockState state,
        BatteryChemistry chemistry,
        int seriesCount,
        int parallelCount
    ) {
        super(type, pos, state);
        this.chemistry = chemistry;
        this.seriesCount = Math.max(1, seriesCount);
        this.parallelCount = Math.max(1, parallelCount);
        this.stateArray[BatteryElement.STATE_SOC] = chemistry.getFactoryCharge();
        this.element = new BatteryElement(chemistry, this.seriesCount, this.parallelCount,
            this::isBmsOpen, telemetryCell);
    }

    public BatteryBlockEntity(BlockPos pos, BlockState state, BatteryChemistry chemistry, int seriesCount, int parallelCount) {
        this(VoltcraftBlockEntityTypes.BATTERY_BLOCK_ENTITY, pos, state, chemistry, seriesCount, parallelCount);
    }

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        this(
            VoltcraftBlockEntityTypes.BATTERY_BLOCK_ENTITY,
            pos,
            state,
            state.getBlock() instanceof BatteryBlock bb ? bb.getChemistry() : BatteryChemistry.LIFEPO4,
            state.getBlock() instanceof BatteryBlock bb ? bb.getSeriesCount() : 15,
            state.getBlock() instanceof BatteryBlock bb ? bb.getParallelCount() : 1
        );
    }

    public BatteryChemistry getChemistry() {
        return chemistry;
    }

    public int getSeriesCount() {
        return seriesCount;
    }

    public int getParallelCount() {
        return parallelCount;
    }

    @Override
    public double getNominalPackVoltage() {
        return chemistry.getNominalVoltage() * seriesCount;
    }

    @Override
    public double getFullPackVoltage() {
        return BatteryElement.packFullVoltage(chemistry, seriesCount);
    }

    @Override
    public double getFloatPackVoltage() {
        return BatteryElement.packFloatVoltage(chemistry, seriesCount);
    }

    public double getTemperatureCelsius() {
        return stateArray[BatteryElement.STATE_TEMP];
    }

    public boolean isBmsOpen() {
        return bmsOpen;
    }

    @Override
    public double getLastTerminalVoltage() {
         double v = telemetryCell[BatteryElement.TELE_V];
        return Double.isFinite(v) ? v : 0.0;
    }

    public double getLastCurrentAmps() {
        double v = telemetryCell[BatteryElement.TELE_I];
        return Double.isFinite(v) ? v : 0.0;
    }

    // Plain display accessors for Block use; grid math reads BE-owned state only.

    @Override
    public double getStateOfCharge() {
        return stateArray[BatteryElement.STATE_SOC];
    }

    public double getStateOfHealth() {
        return stateArray[BatteryElement.STATE_HEALTH] * 100.0;
    }

    public double getElectromotiveForce() {
        if (bmsOpen) {
            return 0.0;
        }
        return BatteryElement.packEmf(chemistry, seriesCount, stateArray[BatteryElement.STATE_SOC]);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public double smoothingOhms() {
        return bmsOpen ? Double.POSITIVE_INFINITY : BatteryElement.packResistance(chemistry, seriesCount, parallelCount,
            stateArray[BatteryElement.STATE_SOC], stateArray[BatteryElement.STATE_TEMP], stateArray[BatteryElement.STATE_HEALTH]);
    }

    @Override
    public boolean hasScrewsOnLid() {
        return true;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return BatteryElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, BatteryBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return BatteryElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        BatteryElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (shortGuard.isOpen()) {
            return DeviceFault.SHORT_CIRCUIT;
        }
        return BatteryElement.fault(chemistry, seriesCount, getStateOfCharge(), getTemperatureCelsius(), volts);
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return BatteryElement.isActiveSource(bmsOpen);
    }

    @Override
    public boolean isACSource() {
        return false;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        if (world != null) {
            age(world.getGameTime());
        }
        // No solve has run yet; telemetry is not a measurement.
        if (!Double.isFinite(telemetryCell[BatteryElement.TELE_V])) {
            return;
        }
        double minPackV = BatteryElement.packMinVoltage(chemistry, seriesCount);
        double recoverV = minPackV + Math.max(1, seriesCount) * BatteryElement.BMS_RECOVERY_HYST_V_PER_CELL;
        double emf = BatteryElement.packEmf(chemistry, seriesCount,
            stateArray[BatteryElement.STATE_SOC]);
        double tempC = stateArray[BatteryElement.STATE_TEMP];
        boolean next;
        boolean wasCut = shortGuard.isOpen();
        if (shortGuard.update(chemistry, parallelCount, telemetryCell[BatteryElement.TELE_I])) {
            next = true;
            if (!wasCut) {
                ShortCircuitEffects.spark(world, worldPosition);
            }
        } else if (tempC > BatteryElement.BMS_OVERTEMP_OPEN_C) {
            // Overtemperature always forces protection, regardless of charge.
            next = true;
        } else if (emf > recoverV && tempC < BatteryElement.BMS_OVERTEMP_CLOSE_C) {
            // Healthy charge: terminal sag is load-induced (inrush, brownout)
            // or a pre-bootstrap artifact, not depletion. Forcing closed keeps
            // the bus former online and lets the bus recover instead of
            // latching open on a transient and dying unrecoverably.
            next = false;
        } else {
            next = BatteryElement.bmsNext(bmsOpen, telemetryCell[BatteryElement.TELE_V],
                tempC, minPackV, seriesCount);
        }
        if (next != bmsOpen) {
            bmsOpen = next;
            setChanged();
        }
        if (world != null && lamps() != toldLamps) {
            toldLamps = lamps();
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Charge lamps that are lit, up to {@link #LAMPS}; -1 when the protection has cut the battery off. */
    public int lamps() {
        return bmsOpen ? -1 : (int) Math.ceil(LAMPS * stateArray[BatteryElement.STATE_SOC] - 0.01);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Catches up with the time since the last call, also when the chunk was not loaded. */
    private void age(long now) {
        if (agedAt < 0L || agedAt > now) {
            agedAt = now;
        } else if (now - agedAt >= AGING_INTERVAL_TICKS) {
            stateArray[BatteryElement.STATE_SOC] *= CellCare.kept(chemistry, now - agedAt);
            agedAt = now;
        }
    }

    public void writeStateData(CompoundTag view) {
        BatteryElement.writeNbt(view, stateArray[BatteryElement.STATE_SOC], stateArray[BatteryElement.STATE_TEMP],
            stateArray[BatteryElement.STATE_HEALTH], bmsOpen);
    }

    public void readStateData(CompoundTag view) {
        BatteryElement.assignState(stateArray, BatteryElement.readNbtState(view));
        this.bmsOpen = BatteryElement.readNbtBmsOpen(view);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        writeStateData(view);
        view.putLong(KEY_AGED_AT, agedAt);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        readStateData(view);
        agedAt = view.contains(KEY_AGED_AT) ? view.getLong(KEY_AGED_AT) : -1L;
    }

    /** A mined pack keeps its charge and wear, so taking it up and putting it down yields no energy. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(VoltcraftDataComponents.BATTERY_CHARGE, stateArray[BatteryElement.STATE_SOC]);
        components.set(VoltcraftDataComponents.BATTERY_HEALTH, stateArray[BatteryElement.STATE_HEALTH]);
        if (agedAt >= 0L) {
            components.set(VoltcraftDataComponents.BATTERY_CHECKED_AT, agedAt);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        stateArray[BatteryElement.STATE_SOC] = input.getOrDefault(
            VoltcraftDataComponents.BATTERY_CHARGE, chemistry.getFactoryCharge());
        stateArray[BatteryElement.STATE_HEALTH] = input.getOrDefault(VoltcraftDataComponents.BATTERY_HEALTH, 1.0);
        agedAt = input.getOrDefault(VoltcraftDataComponents.BATTERY_CHECKED_AT, -1L);
    }
}
