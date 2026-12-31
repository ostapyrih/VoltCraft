package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.simulation.electrical.PackShortGuard;
import com.ostapyrih.voltcraft.block.ShortCircuitEffects;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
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
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.block.storage.BatteryRackBlock;

import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.electrical.RackElement;

/**
 * Modular battery rack bridging 16 item-form cell bays to the kernel island topology.
 * Series mode stages {@code series = count, parallel = 1} (and vice versa for parallel).
 * Kernel state is pack-average {@code [soc, temperatureC, health]}; an empty rack or an
 * open BMS stamps open circuit.
 */
public class BatteryRackBlockEntity extends BlockEntity implements KernelAttachedBlock, StorageBank, Container {

    public enum RackWiringMode {
        SERIES,
        PARALLEL
    }

    public static final int INVENTORY_SIZE = 16;
    private static final int CELL_WRITEBACK_TICKS = 20;



    private final NonNullList<ItemStack> inventory = NonNullList.withSize(INVENTORY_SIZE, ItemStack.EMPTY);

    private final double[] stateArray = RackElement.newStateArray();
    private final double[] telemetryCell = new double[]{Double.NaN, Double.NaN};
    private boolean bmsOpen;
    private final PackShortGuard shortGuard = new PackShortGuard();
    /** Pack charge the cell items currently account for; the kernel state runs ahead of it. */
    private double cellSoc;
    private double cellHealth = 1.0;
    private RackWiringMode wiringMode = RackWiringMode.SERIES;

    private final ElectricalElement element;

    public BatteryRackBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.BATTERY_RACK_BLOCK_ENTITY, pos, state);
        this.element = new RackElement(this::getSlottedCellCount,
            () -> wiringMode == RackWiringMode.SERIES, this::isBmsOpen, this::getChemistry, telemetryCell);
    }

    public int getSlottedCellCount() {
        int count = 0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                count++;
            }
        }
        return count;
    }

    /** Chemistry of the slotted cells; a rack holds one chemistry at a time (see {@link #canPlaceItem}). */
    public BatteryChemistry getChemistry() {
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem cell) {
                return cell.getChemistry();
            }
        }
        return RackElement.DEFAULT_CHEMISTRY;
    }

    /** Books the charge moved by the kernel since the last call into the cell items. */
    private void writePackStateToCells() {
        double delta = stateArray[BatteryElement.STATE_SOC] - cellSoc;
        double temperature = stateArray[BatteryElement.STATE_TEMP];
        double wear = stateArray[BatteryElement.STATE_HEALTH] - cellHealth;
        if (delta == 0.0 && wear == 0.0 && temperature == getAverageTemperatureCelsius()) {
            return;
        }
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                BatteryCellItem.setCharge(stack, BatteryCellItem.getCharge(stack) + delta);
                BatteryCellItem.setHealth(stack, BatteryCellItem.getHealth(stack) + wear);
                BatteryCellItem.setTemperature(stack, temperature);
            }
        }
        cellSoc = stateArray[BatteryElement.STATE_SOC];
        cellHealth = stateArray[BatteryElement.STATE_HEALTH];
    }

    /** Restages the pack-average kernel state after the set of cells changed. */
    private void readPackStateFromCells() {
        int count = 0;
        double health = 0.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                health += BatteryCellItem.getHealth(stack);
                count++;
            }
        }
        cellSoc = averageCellCharge();
        stateArray[BatteryElement.STATE_SOC] = cellSoc;
        stateArray[BatteryElement.STATE_TEMP] = getAverageTemperatureCelsius();
        cellHealth = count > 0 ? health / count : 1.0;
        stateArray[BatteryElement.STATE_HEALTH] = cellHealth;
    }

    @Override
    public double getNominalPackVoltage() {
        return getSlottedCellCount() == 0 ? 0.0
            : getChemistry().getNominalVoltage() * ((RackElement) element).stagedSeries();
    }

    @Override
    public double getFullPackVoltage() {
        return getSlottedCellCount() == 0 ? 0.0
            : BatteryElement.packFullVoltage(getChemistry(), ((RackElement) element).stagedSeries());
    }

    @Override
    public double getFloatPackVoltage() {
        return getSlottedCellCount() == 0 ? 0.0
            : BatteryElement.packFloatVoltage(getChemistry(), ((RackElement) element).stagedSeries());
    }

    public RackWiringMode getWiringMode() {
        return wiringMode;
    }

    public void setWiringMode(RackWiringMode mode) {
        this.wiringMode = mode;
        setChanged();
    }

    public void toggleWiringMode() {
        this.wiringMode = (this.wiringMode == RackWiringMode.SERIES) ? RackWiringMode.PARALLEL : RackWiringMode.SERIES;
        showCells();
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

    public double getAverageTemperatureCelsius() {
        int count = 0;
        double totalTemp = 0.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                totalTemp += BatteryCellItem.getTemperature(stack);
                count++;
            }
        }
        return count > 0 ? (totalTemp / count) : 20.0;
    }

    @Override
    public double getTemperatureCelsius() {
        return getMaxCellTemperatureCelsius();
    }

    public double getMaxCellTemperatureCelsius() {
        double maxT = 20.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                maxT = Math.max(maxT, BatteryCellItem.getTemperature(stack));
            }
        }
        return maxT;
    }

    public void tick(ServerLevel world) {
        if (world.getGameTime() % CELL_WRITEBACK_TICKS == 0) {
            writePackStateToCells();
            boolean aged = false;
            for (ItemStack stack : inventory) {
                aged |= CellCare.settle(stack, world.getGameTime());
            }
            if (aged) {
                readPackStateFromCells();
                setChanged();
            }
        }
    }

    /** Charge right now: what the cells show plus what has flowed since they were last updated. */
    @Override
    public double getStateOfCharge() {
        if (getSlottedCellCount() == 0) {
            return 0.0;
        }
        double moved = stateArray[BatteryElement.STATE_SOC] - cellSoc;
        return Math.max(0.0, Math.min(1.0, averageCellCharge() + moved));
    }

    private double averageCellCharge() {
        int count = getSlottedCellCount();
        if (count == 0) return 0.0;
        double totalSoc = 0.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem) {
                totalSoc += BatteryCellItem.getCharge(stack);
            }
        }
        return totalSoc / count;
    }

    public double getElectromotiveForce() {
        if (getStateOfCharge() <= 0.001) return 0.0;

        int count = getSlottedCellCount();
        if (count == 0) return 0.0;

        double totalV = 0.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem cellItem) {
                totalV += BatteryCellItem.getTerminalVoltage(stack, cellItem.getChemistry());
            }
        }

        if (wiringMode == RackWiringMode.PARALLEL) {
            return totalV / count;
        } else {
            return totalV;
        }
    }

    public double getMaxStorageJoules() {
        double joules = 0.0;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof BatteryCellItem cellItem) {
                BatteryChemistry chem = cellItem.getChemistry();
                joules += chem.getCapacityAmpHours() * chem.getNominalVoltage() * 3600.0;
            }
        }
        return joules;
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public boolean hasScrewsOnLid() {
        return true;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return RackElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, BatteryRackBlock.FACING);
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
        return getSlottedCellCount() == 0 ? DeviceFault.EMPTY : BatteryElement.fault(getChemistry(),
            ((RackElement) element).stagedSeries(), getStateOfCharge(), stateArray[BatteryElement.STATE_TEMP], volts);
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return RackElement.isActiveSource(bmsOpen, getSlottedCellCount());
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
        // No solve has run yet; telemetry is not a measurement.
        if (!Double.isFinite(telemetryCell[BatteryElement.TELE_V])) {
            return;
        }
        RackElement self = (RackElement) element;
        double minPackV = self.stagedMinVoltage();
        int series = self.stagedSeries();
        double recoverV = minPackV + Math.max(1, series) * BatteryElement.BMS_RECOVERY_HYST_V_PER_CELL;
        double emf = self.stagedEmf(stateArray[BatteryElement.STATE_SOC]);
        double tempC = stateArray[BatteryElement.STATE_TEMP];
        boolean next;
        boolean wasCut = shortGuard.isOpen();
        if (shortGuard.update(getChemistry(), self.stagedParallel(), telemetryCell[BatteryElement.TELE_I])) {
            next = true;
            if (!wasCut) {
                ShortCircuitEffects.spark(world, worldPosition);
            }
        } else if (tempC > BatteryElement.BMS_OVERTEMP_OPEN_C) {
            next = true;
        } else if (emf > recoverV && tempC < BatteryElement.BMS_OVERTEMP_CLOSE_C) {
            // Healthy charge: terminal sag is load-induced, not depletion.
            next = false;
        } else {
            next = BatteryElement.bmsNext(bmsOpen,
                telemetryCell[BatteryElement.TELE_V], tempC, minPackV, series);
        }
        if (next != bmsOpen) {
            bmsOpen = next;
            setChanged();
        }
    }

    // ==================== Inventory Implementation ====================

    @Override
    public int getContainerSize() {
        return INVENTORY_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return inventory.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        writePackStateToCells();
        ItemStack result = ContainerHelper.removeItem(inventory, slot, amount);
        readPackStateFromCells();
        if (!result.isEmpty()) showCells();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        writePackStateToCells();
        ItemStack result = ContainerHelper.takeItem(inventory, slot);
        readPackStateFromCells();
        if (!result.isEmpty()) showCells();
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        writePackStateToCells();
        inventory.set(slot, stack);
        readPackStateFromCells();
        showCells();
    }

    /** The cells are seen in their places. */
    private void showCells() {
        setChanged();
        if (level instanceof ServerLevel) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public int getMaxStackSize() {
        return 1; // One cell per bay
    }

    /** Only cells, and only of the chemistry already slotted: the pack is simulated as one string. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return stack.getItem() instanceof BatteryCellItem cell
            && (getSlottedCellCount() == 0 || cell.getChemistry() == getChemistry());
    }

    /** Drops the cells with their charge up to date; call while the block is being removed. */
    public void dropCells(Level world) {
        writePackStateToCells();
        Containers.dropContents(world, worldPosition, this);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        inventory.clear();
        readPackStateFromCells();
        showCells();
    }

    public void writeStateData(CompoundTag view) {
        RackElement.writeNbt(view, stateArray[BatteryElement.STATE_SOC],
            stateArray[BatteryElement.STATE_TEMP], stateArray[BatteryElement.STATE_HEALTH],
            bmsOpen, wiringMode == RackWiringMode.SERIES);
    }

    public void readStateData(CompoundTag view) {
        BatteryElement.assignState(stateArray, RackElement.readNbtState(view));
        this.bmsOpen = RackElement.readNbtBmsOpen(view);
        this.wiringMode = RackElement.readNbtSeriesMode(view)
            ? RackWiringMode.SERIES : RackWiringMode.PARALLEL;
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        writePackStateToCells();
        ContainerHelper.saveAllItems(view, this.inventory, registries);
        writeStateData(view);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        inventory.clear();
        ContainerHelper.loadAllItems(view, this.inventory, registries);
        readStateData(view);
        readPackStateFromCells(); // the cells are the source of truth
    }
}
