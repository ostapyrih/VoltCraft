package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
import com.ostapyrih.voltcraft.simulation.chemistry.CellCharger;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeLoadElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Charger for loose cells: four independent bays on a 5 V (USB) or 12 V DC supply. It takes at most
 * 3 A from the supply, so 12 V charges faster than 5 V, and draws less when the supply sags.
 */
public class BatteryChargerBlockEntity extends BlockEntity implements KernelAttachedBlock, Container, MenuProvider {
    public static final int BAYS = 4;
    /** USB allows 4.75 V at the plug; below this the charger eases off. */
    public static final double MIN_VOLTS = 4.5;
    /** A 12 V battery system reaches 14.6 V while it is charged itself. */
    public static final double MAX_VOLTS = 16.0;
    public static final double MAX_INPUT_AMPS = 3.0;
    public static final double EFFICIENCY = 0.90;
    private static final double RESTART_VOLTS = 4.7;
    private static final double COLLAPSED_VOLTS = 4.0;
    private static final int STEP_TICKS = 10;

    private final NonNullList<ItemStack> cells = NonNullList.withSize(BAYS, ItemStack.EMPTY);
    private final double[] bayAmps = new double[BAYS];
    private final double[] telemetry = new double[2];
    /** Share of the wanted power the supply has proven to carry. */
    private double supplyShare;
    private double wantedCellWatts;
    private double demandWatts;
    private double inputJoules;
    private int stepTicks;
    private boolean alternating;

    private final ElectricalElement element = new CreativeLoadElement(() -> CreativeLoadElement.MODE_POWER,
        () -> demandWatts, () -> demandWatts > 0.0, () -> 5.0, telemetry);

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case BatteryChargerScreenHandler.PROP_VOLTS_X100 -> (int) Math.round(volts() * 100.0);
                case BatteryChargerScreenHandler.PROP_WATTS_X100 -> (int) Math.round(volts() * telemetry[CreativeLoadElement.TELE_I] * 100.0);
                case BatteryChargerScreenHandler.PROP_FAULT -> fault(Math.abs(volts()), alternating ? 1.0 : 0.0).ordinal();
                default -> (int) Math.round(bayAmps[index - BatteryChargerScreenHandler.PROP_BAY_AMPS_X100] * 100.0);
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return BatteryChargerScreenHandler.PROPERTY_COUNT;
        }
    };

    public BatteryChargerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.BATTERY_CHARGER_BLOCK_ENTITY, pos, state);
    }

    private double volts() {
        return telemetry[CreativeLoadElement.TELE_V];
    }

    /** Current into the cell of one bay. */
    public double getBayAmps(int bay) {
        return bayAmps[bay];
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        IslandContext island = GridManager.get(world).getIslandOf(this);
        alternating = island != null && island.inputFrequencyHz(worldPosition) > 0.0;
        double volts = volts();
        inputJoules += Math.max(0.0, volts * telemetry[CreativeLoadElement.TELE_I]) * GridConstants.DT;
        if (++stepTicks >= STEP_TICKS) {
            stepCells(island != null ? island.ambientC(worldPosition) : GridConstants.AMBIENT_C, world.getGameTime());
        }
        if (alternating || volts < COLLAPSED_VOLTS || volts > MAX_VOLTS) {
            supplyShare = 0.0;
        } else if (volts < MIN_VOLTS) {
            supplyShare *= 0.8;
        } else if (volts > RESTART_VOLTS) {
            supplyShare = Math.min(1.0, supplyShare + 0.05);
        }
        demandWatts = supplyShare * Math.min(wantedCellWatts / EFFICIENCY, MAX_INPUT_AMPS * Math.max(0.0, volts));
    }

    /** Hands the energy that arrived since the last step to the cells, in the proportion they ask for it. */
    private void stepCells(double airC, long now) {
        double seconds = stepTicks * GridConstants.DT;
        double available = inputJoules * EFFICIENCY / seconds;
        double wanted = wantedCellWatts();
        double share = wanted > 0.0 ? Math.min(1.0, available / wanted) : 0.0;
        for (int i = 0; i < BAYS; i++) {
            ItemStack stack = cells.get(i);
            bayAmps[i] = 0.0;
            if (stack.getItem() instanceof BatteryCellItem item) {
                CellCare.settle(stack, now);
                CellCharger.Cell cell = cellOf(stack);
                double amps = share * CellCharger.wantedAmps(item.getChemistry(), cell);
                CellCharger.Cell next = CellCharger.charge(item.getChemistry(), cell, amps, seconds, airC);
                bayAmps[i] = amps;
                if (amps > 0.0) {
                    BatteryCellItem.setCharge(stack, next.charge());
                    BatteryCellItem.setHealth(stack, next.health());
                }
                // Whole degrees at rest, so that finished cells stack again.
                double temperature = amps == 0.0 && Math.abs(next.temperatureC() - airC) < 1.0
                    ? Math.round(airC) : next.temperatureC();
                if (temperature != cell.temperatureC()) {
                    BatteryCellItem.setTemperature(stack, temperature);
                }
                setChanged();
            }
        }
        inputJoules = 0.0;
        stepTicks = 0;
        wantedCellWatts = wantedCellWatts();
    }

    private double wantedCellWatts() {
        double watts = 0.0;
        for (ItemStack stack : cells) {
            if (stack.getItem() instanceof BatteryCellItem item) {
                CellCharger.Cell cell = cellOf(stack);
                watts += CellCharger.watts(item.getChemistry(), cell, CellCharger.wantedAmps(item.getChemistry(), cell));
            }
        }
        return watts;
    }

    private static CellCharger.Cell cellOf(ItemStack stack) {
        return new CellCharger.Cell(BatteryCellItem.getCharge(stack), BatteryCellItem.getHealth(stack),
            BatteryCellItem.getTemperature(stack));
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        if (frequencyHz > 0.0) {
            return DeviceFault.WRONG_CURRENT;
        }
        if (volts() < -1.0) {
            return DeviceFault.REVERSED;
        }
        if (volts > MAX_VOLTS) {
            return DeviceFault.OVERVOLTAGE;
        }
        return volts < MIN_VOLTS ? DeviceFault.UNDERVOLTAGE : anyCellTooCold() ? DeviceFault.TOO_COLD : DeviceFault.NONE;
    }

    private boolean anyCellTooCold() {
        return cells.stream().anyMatch(stack -> stack.getItem() instanceof BatteryCellItem item
            && item.getChemistry().isRechargeable() && BatteryCellItem.getCharge(stack) < 1.0
            && BatteryCellItem.getTemperature(stack) < item.getChemistry().getMinChargeTempCelsius());
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    /** Minus on the left side, plus on the right, seen from the front. */
    @Override
    public BlockPos[] getTerminalPositions() {
        Direction facing = BlockEntityFacing.readOrNorth(this, BatteryChargerBlock.FACING);
        return new BlockPos[]{worldPosition.relative(BatteryChargerBlock.minusSide(facing)),
            worldPosition.relative(BatteryChargerBlock.minusSide(facing).getOpposite())};
    }

    @Override
    public double[] getStateArray() {
        return new double[0];
    }

    @Override
    public void setStateArray(double[] state) {
    }

    @Override
    public BlockPos getBlockPos() {
        return worldPosition;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player player) {
        return new BatteryChargerScreenHandler(syncId, inventory, this, data);
    }

    @Override
    public int getContainerSize() {
        return BAYS;
    }

    @Override
    public boolean isEmpty() {
        return cells.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return cells.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(cells, slot, amount);
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(cells, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        cells.set(slot, stack);
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    /** Rechargeable cells only: a primary cell would leak or burst. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return accepts(stack);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof BatteryCellItem cell && cell.getChemistry().isRechargeable();
    }

    /** Hoppers take out finished cells only. */
    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        return BatteryCellItem.getCharge(stack) >= 1.0;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        cells.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        ContainerHelper.saveAllItems(view, cells, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        cells.clear();
        ContainerHelper.loadAllItems(view, cells, registries);
    }
}
