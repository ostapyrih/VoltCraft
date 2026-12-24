package com.ostapyrih.voltcraft.screen.handler;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryChargerBlockEntity;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Four charging bays, the player's inventory, and live figures of the supply and each bay. */
public class BatteryChargerScreenHandler extends AbstractContainerMenu {
    public static final int PROP_VOLTS_X100 = 0;
    public static final int PROP_WATTS_X100 = 1;
    public static final int PROP_FAULT = 2;
    public static final int PROP_BAY_AMPS_X100 = 3;
    public static final int PROPERTY_COUNT = PROP_BAY_AMPS_X100 + BatteryChargerBlockEntity.BAYS;

    public static final int BAY_X = 28;
    public static final int BAY_STEP = 34;
    public static final int BAY_Y = 34;
    public static final int INVENTORY_Y = 98;

    private final Container bays;
    private final ContainerData data;

    public BatteryChargerScreenHandler(int syncId, Inventory inventory) {
        this(syncId, inventory, new SimpleContainer(BatteryChargerBlockEntity.BAYS), new SimpleContainerData(PROPERTY_COUNT));
    }

    public BatteryChargerScreenHandler(int syncId, Inventory inventory, Container bays, ContainerData data) {
        super(VoltcraftScreenHandlers.BATTERY_CHARGER_SCREEN_HANDLER, syncId);
        this.bays = bays;
        this.data = data;
        for (int i = 0; i < BatteryChargerBlockEntity.BAYS; i++) {
            addSlot(new Slot(bays, i, BAY_X + i * BAY_STEP, BAY_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return BatteryChargerBlockEntity.accepts(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    public double volts() {
        return data.get(PROP_VOLTS_X100) / 100.0;
    }

    public double watts() {
        return data.get(PROP_WATTS_X100) / 100.0;
    }

    public double bayAmps(int bay) {
        return data.get(PROP_BAY_AMPS_X100 + bay) / 100.0;
    }

    public DeviceFault fault() {
        DeviceFault[] all = DeviceFault.values();
        int ordinal = data.get(PROP_FAULT);
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : DeviceFault.NONE;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int bayCount = BatteryChargerBlockEntity.BAYS;
        boolean moved = index < bayCount
            ? moveItemStackTo(stack, bayCount, slots.size(), true)
            : moveItemStackTo(stack, 0, bayCount, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return bays.stillValid(player);
    }
}
