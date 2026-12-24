package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.item.tool.MultimeterItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryBayScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.Locale;

/** Three cell slots, the supply voltage they give, and the player's inventory. */
public class BatteryBayScreen extends VoltcraftHandledScreen<BatteryBayScreenHandler> {
    private static final String KEY = "item.voltcraft.multimeter.";

    public BatteryBayScreen(BatteryBayScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = BatteryBayScreenHandler.INVENTORY_Y + 82;
        this.inventoryLabelY = BatteryBayScreenHandler.INVENTORY_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        context.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF14171A);
        context.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFF38404A);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            context.fill(x, y, x + 18, y + 18, 0xFF22272E);
            context.renderOutline(x, y, 18, 18, 0xFF38404A);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        context.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFD700, false);
        context.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8B949E, false);
        BatteryBay.Status status = BatteryBay.status(menu.cells(), MultimeterItem.SUPPLY_AMPS, MultimeterItem.ON_SECONDS);
        boolean ready = status == BatteryBay.Status.READY;
        Component text = ready
            ? Component.translatable(KEY + "supply", String.format(Locale.ROOT, "%.2f V",
                BatteryBay.volts(menu.cells(), MultimeterItem.SUPPLY_AMPS)))
            : Component.translatable(KEY + "bay." + status.name().toLowerCase(Locale.ROOT));
        context.drawString(font, text, (imageWidth - font.width(text)) / 2, 47, ready ? 0xFF7EE787 : 0xFFFF7B72, false);
        Component hint = Component.translatable(KEY + "bay.sizes");
        context.drawString(font, hint, (imageWidth - font.width(hint)) / 2, 59, 0xFF8B949E, false);
    }
}
