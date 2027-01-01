package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.item.battery.CellCharging;
import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import java.util.Arrays;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Charger for loose cells on a USB cable: a tray with four bays. It shares 2 A among the cells in it, and
 * never asks the adapter for more than that can give.
 */
public class BatteryChargerBlockEntity extends ElectricalBlockEntity implements Container, MenuProvider {
    public static final int BAYS = 4;
    public static final double MIN_VOLTS = 4.2;
    public static final double MAX_VOLTS = 5.6;
    /** Leaves an adapter of 2 A a little room for the loss in the cable. */
    public static final double MAX_WATTS = 8.5;
    public static final double EFFICIENCY = 0.90;
    /** Current of all bays together. */
    public static final double TOTAL_AMPS = 2.0;
    private static final double IDLE_WATTS = 0.05;
    private static final int STEP_TICKS = 10;

    /** What the lamp of a bay shows. */
    public enum Lamp { OFF, CHARGING, FULL }

    private final NonNullList<ItemStack> cells = NonNullList.withSize(BAYS, ItemStack.EMPTY);
    private final double[] bayAmps = new double[BAYS];
    private final Lamp[] lamps = {Lamp.OFF, Lamp.OFF, Lamp.OFF, Lamp.OFF};
    private double wantedCellWatts;
    private double inputJoules;
    private int stepTicks;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            PortReading in = getElectricalDevice().input().reading();
            return switch (index) {
                case BatteryChargerScreenHandler.PROP_VOLTS_X100 -> (int) Math.round(in.volts() * 100.0);
                case BatteryChargerScreenHandler.PROP_WATTS_X100 -> (int) Math.round(in.watts() * 100.0);
                case BatteryChargerScreenHandler.PROP_FAULT -> fault().ordinal();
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

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.input(InputSpec.constantPower(5.0, () -> IDLE_WATTS + Math.min(MAX_WATTS, wantedCellWatts / EFFICIENCY)).dc()
            .range(MIN_VOLTS, MAX_VOLTS).plug(PlugType.USB).cordAt(8.0, 3.1, 11.9, RelativeSide.TOP));
    }

    /** Current into the cell of one bay. */
    public double getBayAmps(int bay) {
        return bayAmps[bay];
    }

    public Lamp getLamp(int bay) {
        return lamps[bay];
    }

    /** Current each cell may take: the more cells still charge, the less. */
    private double ampsPerBay() {
        long charging = cells.stream().filter(stack -> accepts(stack) && BatteryCellItem.getCharge(stack) < 1.0).count();
        return TOTAL_AMPS / Math.max(1, charging);
    }

    @Override
    protected void electricalTick() {
        boolean powered = getElectricalDevice().input().isPowered();
        if (powered) {
            inputJoules += getElectricalDevice().input().reading().watts() * GridConstants.DT;
        }
        if (++stepTicks < STEP_TICKS || level == null) {
            return;
        }
        // Hands the energy that arrived since the last step to the cells, in the proportion they ask for it.
        double seconds = stepTicks * GridConstants.DT;
        double available = Math.max(0.0, inputJoules / seconds - IDLE_WATTS) * EFFICIENCY;
        double most = ampsPerBay();
        double wanted = CellCharging.wantedWatts(cells, most);
        double share = wanted > 0.0 ? Math.min(1.0, available / wanted) : 0.0;
        double airC = AmbientTemperature.now(level, worldPosition);
        boolean changed = false;
        for (int i = 0; i < BAYS; i++) {
            bayAmps[i] = CellCharging.step(cells.get(i), share, seconds, airC, level.getGameTime(), most);
            Lamp lamp = !powered || !accepts(cells.get(i)) ? Lamp.OFF
                : BatteryCellItem.getCharge(cells.get(i)) >= 1.0 ? Lamp.FULL : bayAmps[i] > 0.0 ? Lamp.CHARGING : Lamp.OFF;
            changed |= lamp != lamps[i];
            lamps[i] = lamp;
        }
        if (!isEmpty()) {
            setChanged();
        }
        if (changed) {
            show();
        }
        wantedCellWatts = CellCharging.wantedWatts(cells, ampsPerBay());
        inputJoules = 0.0;
        stepTicks = 0;
    }

    /** Lets players nearby see the cells and lamps. */
    private void show() {
        setChanged();
        if (level instanceof ServerLevel) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private DeviceFault fault() {
        return !getElectricalDevice().input().isPowered() ? DeviceFault.UNDERVOLTAGE : anyCellTooCold() ? DeviceFault.TOO_COLD : DeviceFault.NONE;
    }

    private boolean anyCellTooCold() {
        return cells.stream().anyMatch(stack -> stack.getItem() instanceof BatteryCellItem item
            && item.getChemistry().isRechargeable() && BatteryCellItem.getCharge(stack) < 1.0
            && BatteryCellItem.getTemperature(stack) < item.getChemistry().getMinChargeTempCelsius());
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
        show();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(cells, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        cells.set(slot, stack);
        show();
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
        show();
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
        int[] shown = view.getIntArray("lamps");
        for (int i = 0; i < shown.length && i < BAYS; i++) {
            lamps[i] = Lamp.values()[Math.clamp(shown[i], 0, Lamp.values().length - 1)];
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putIntArray("lamps", Arrays.stream(lamps).mapToInt(Enum::ordinal).toArray());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
