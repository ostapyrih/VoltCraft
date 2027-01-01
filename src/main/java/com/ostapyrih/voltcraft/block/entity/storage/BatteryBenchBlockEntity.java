package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.item.battery.CellCharging;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.screen.handler.BatteryBenchScreenHandler;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Battery tester on the mains: one place for a loose cell or a whole tool. It charges what can be charged
 * and, while it has power, its screen tells how good the cells still are.
 */
public class BatteryBenchBlockEntity extends ElectricalBlockEntity implements Container, MenuProvider {
    public static final double EFFICIENCY = 0.85;
    /** Display and measuring circuit. */
    public static final double IDLE_WATTS = 3.0;
    private static final int STEP_TICKS = 10;

    private final NonNullList<ItemStack> place = NonNullList.withSize(1, ItemStack.EMPTY);
    private double wantedWatts;
    private double inputJoules;
    private double amps;
    private int stepTicks;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case BatteryBenchScreenHandler.PROP_POWERED -> isPowered() ? 1 : 0;
                case BatteryBenchScreenHandler.PROP_WATTS_X10 ->
                    (int) Math.round(getElectricalDevice().input().reading().watts() * 10.0);
                default -> (int) Math.round(amps * 1000.0);
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return BatteryBenchScreenHandler.PROPERTY_COUNT;
        }
    };

    public BatteryBenchBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.BATTERY_BENCH_BLOCK_ENTITY, pos, state);
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.constantPower(230.0, () -> IDLE_WATTS + wantedWatts / EFFICIENCY).ac().range(100.0, 250.0).plug(PlugType.EURO).cordAt(4.3, 5.0, 15.4));
    }

    public boolean isPowered() {
        return getElectricalDevice().input().isPowered();
    }

    /** Current into each cell on the bench. */
    public double getAmps() {
        return amps;
    }

    /** The cells of what lies on the bench: the cell itself, or those inside the tool. */
    public static List<ItemStack> cellsOf(ItemStack stack) {
        return stack.getItem() instanceof BatteryPowered ? BatteryBay.cells(stack)
            : stack.isEmpty() ? List.of() : List.of(stack);
    }

    @Override
    protected void electricalTick() {
        if (isPowered()) {
            inputJoules += getElectricalDevice().input().reading().watts() * GridConstants.DT;
        }
        if (++stepTicks < STEP_TICKS || level == null) {
            return;
        }
        double seconds = stepTicks * GridConstants.DT;
        List<ItemStack> cells = cellsOf(place.getFirst());
        double available = Math.max(0.0, inputJoules / seconds - IDLE_WATTS) * EFFICIENCY;
        double wanted = CellCharging.wantedWatts(cells);
        double share = wanted > 0.0 ? Math.min(1.0, available / wanted) : isPowered() ? 1.0 : 0.0;
        amps = 0.0;
        if (!cells.isEmpty()) {
            double airC = AmbientTemperature.now(level, worldPosition);
            for (ItemStack cell : cells) {
                amps = Math.max(amps, CellCharging.step(cell, share, seconds, airC, level.getGameTime()));
            }
            if (place.getFirst().getItem() instanceof BatteryPowered) {
                BatteryBay.setCells(place.getFirst(), cells);
            }
            setChanged();
        }
        wantedWatts = CellCharging.wantedWatts(cells);
        inputJoules = 0.0;
        stepTicks = 0;
    }

    public static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof BatteryCellItem || stack.getItem() instanceof BatteryPowered;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player player) {
        return new BatteryBenchScreenHandler(syncId, inventory, this, data);
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return place.getFirst().isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return place.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(place, slot, amount);
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(place, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        place.set(slot, stack);
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return accepts(stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        place.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        ContainerHelper.saveAllItems(view, place, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        place.clear();
        ContainerHelper.loadAllItems(view, place, registries);
    }
}
