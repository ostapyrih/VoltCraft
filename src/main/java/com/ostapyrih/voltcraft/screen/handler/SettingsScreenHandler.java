package com.ostapyrih.voltcraft.screen.handler;

import com.ostapyrih.voltcraft.block.wiring.Adjustable;
import com.ostapyrih.voltcraft.screen.VoltcraftScreenHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Settings of an {@link Adjustable}: every line has four buttons. */
public class SettingsScreenHandler extends AbstractContainerMenu implements BlockBoundScreenHandler {
    /** What the buttons of a line add, from left to right. */
    public static final int[] STEPS = {-5, -1, 1, 5};
    private final Player player;
    private final BlockPos pos;
    private final int part;

    public SettingsScreenHandler(int id, Inventory inventory, BlockPos pos, int part) {
        super(VoltcraftScreenHandlers.SETTINGS_SCREEN_HANDLER, id);
        this.player = inventory.player;
        this.pos = pos;
        this.part = part;
    }

    @Override
    public BlockPos getPos() {
        return pos;
    }

    public int part() {
        return part;
    }

    @Nullable
    public Adjustable device() {
        return player.level().getBlockEntity(pos) instanceof Adjustable device && !device.settings(part).isEmpty() ? device : null;
    }

    @Override
    public boolean clickMenuButton(Player user, int button) {
        Adjustable device = device();
        int setting = button / STEPS.length;
        if (device == null || button < 0 || setting >= device.settings(part).size()) {
            return false;
        }
        device.adjust(part, setting, STEPS[button % STEPS.length]);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player user, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player user) {
        return device() != null && user.canInteractWithBlock(pos, 4.0);
    }
}
