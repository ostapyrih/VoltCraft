package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.screen.handler.BatteryBayScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** The cell slots, the supply voltage they give, and the player's inventory. */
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
        renderSlotWindow(context);
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        context.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFD700, false);
        context.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8B949E, false);
        BatteryBaySpec spec = menu.spec();
        BatteryBaySpec.Status status = BatteryBay.status(menu.cells(), spec, spec.watts(), 0.0);
        boolean ready = status == BatteryBaySpec.Status.READY;
        Component text = ready
            ? Component.translatable(KEY + "supply", String.format(Locale.ROOT, "%.2f V",
                BatteryBay.volts(menu.cells(), spec.watts())))
            : Component.translatable(KEY + "bay." + status.name().toLowerCase(Locale.ROOT));
        drawCentered(context, text, imageWidth / 2, 47, ready ? 0xFF7EE787 : 0xFFFF7B72);
        drawCentered(context, Component.translatable(KEY + "bay.sizes", spec.cells(),
            Component.translatable("voltcraft.cell_size." + spec.size().name().toLowerCase(Locale.ROOT))), imageWidth / 2, 59, 0xFF8B949E);
    }
}
