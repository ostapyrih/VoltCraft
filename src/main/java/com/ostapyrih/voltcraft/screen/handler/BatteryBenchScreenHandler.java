package com.ostapyrih.voltcraft.screen.handler;

import com.ostapyrih.voltcraft.block.entity.storage.BatteryBenchBlockEntity;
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

/** One place for a cell or a tool, and the player's inventory. The figures come from the item itself. */
public class BatteryBenchScreenHandler extends AbstractContainerMenu {
    public static final int PROP_POWERED = 0;
    public static final int PROP_WATTS_X10 = 1;
    public static final int PROP_AMPS_X1000 = 2;
    public static final int PROPERTY_COUNT = 3;
    public static final int PLACE_X = 12;
    public static final int PLACE_Y = 34;
    public static final int INVENTORY_Y = 108;

    private final Container place;
    private final ContainerData data;

    public BatteryBenchScreenHandler(int syncId, Inventory inventory) {
        this(syncId, inventory, new SimpleContainer(1), new SimpleContainerData(PROPERTY_COUNT));
    }

    public BatteryBenchScreenHandler(int syncId, Inventory inventory, Container place, ContainerData data) {
        super(VoltcraftScreenHandlers.BATTERY_BENCH_SCREEN_HANDLER, syncId);
        this.place = place;
        this.data = data;
        addSlot(new Slot(place, 0, PLACE_X, PLACE_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BatteryBenchBlockEntity.accepts(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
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

    public boolean isPowered() {
        return data.get(PROP_POWERED) != 0;
    }

    public double watts() {
        return data.get(PROP_WATTS_X10) / 10.0;
    }

    public double amps() {
        return data.get(PROP_AMPS_X1000) / 1000.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (!(index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : moveItemStackTo(stack, 0, 1, false))) {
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
        return place.stillValid(player);
    }
}
