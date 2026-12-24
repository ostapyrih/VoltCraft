package com.ostapyrih.voltcraft.screen.handler;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import net.minecraft.core.NonNullList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Battery compartment of the tool in the player's hand. Every change goes into the tool at once. */
public class BatteryBayScreenHandler extends AbstractContainerMenu {
    public static final int BAY_Y = 24;
    public static final int INVENTORY_Y = 84;

    private final ItemStack tool;
    private final InteractionHand hand;
    /** Inventory slot of the tool, which must stay where it is while its bay is open; -1 for the off hand. */
    private final int toolSlot;
    private final BatteryBaySpec spec;
    private final SimpleContainer bay;

    public BatteryBayScreenHandler(int syncId, Inventory inventory, InteractionHand hand) {
        super(VoltcraftScreenHandlers.BATTERY_BAY_SCREEN_HANDLER, syncId);
        this.hand = hand;
        this.tool = inventory.player.getItemInHand(hand);
        this.toolSlot = hand == InteractionHand.MAIN_HAND ? inventory.selected : -1;
        this.spec = BatteryBay.spec(tool);
        this.bay = new SimpleContainer(spec.cells()) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        int left = 89 - spec.cells() * 9;
        NonNullList<ItemStack> cells = BatteryBay.cells(tool);
        for (int i = 0; i < spec.cells(); i++) {
            bay.setItem(i, cells.get(i));
        }
        if (!inventory.player.level().isClientSide()) {
            bay.addListener(changed -> BatteryBay.setCells(tool, bay.getItems()));
        }
        for (int i = 0; i < spec.cells(); i++) {
            addSlot(new Slot(bay, i, left + i * 18, BAY_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return getItem().isEmpty() && BatteryBay.accepts(spec, stack, bay.getItems());
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            boolean locked = column == toolSlot;
            addSlot(new Slot(inventory, column, 8 + column * 18, INVENTORY_Y + 58) {
                @Override
                public boolean mayPickup(Player player) {
                    return !locked;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !locked;
                }
            });
        }
    }

    /** Cells as they lie in the open compartment. */
    public NonNullList<ItemStack> cells() {
        return bay.getItems();
    }

    public BatteryBaySpec spec() {
        return spec;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        // Number keys and F would swap the tool itself away.
        if (type == ClickType.SWAP && button == (toolSlot >= 0 ? toolSlot : Inventory.SLOT_OFFHAND)) {
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < spec.cells()) {
            if (!moveItemStackTo(stack, spec.cells(), slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, spec.cells(), false)) {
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
        return !tool.isEmpty() && player.getItemInHand(hand) == tool;
    }
}
