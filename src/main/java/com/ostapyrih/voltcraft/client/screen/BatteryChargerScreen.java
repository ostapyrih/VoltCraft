package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Supply on top, charge and current under every bay, and the reason when it does not charge. */
public class BatteryChargerScreen extends VoltcraftHandledScreen<BatteryChargerScreenHandler> {
    private static final String KEY = "block.voltcraft.battery_charger.";

    public BatteryChargerScreen(BatteryChargerScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = BatteryChargerScreenHandler.INVENTORY_Y + 82;
        this.inventoryLabelY = BatteryChargerScreenHandler.INVENTORY_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        renderSlotWindow(context);
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        context.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFD700, false);
        context.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8B949E, false);
        DeviceFault fault = menu.fault();
        boolean ready = fault == DeviceFault.NONE;
        Component supply = ready
            ? Component.literal(String.format(Locale.ROOT, "%.2f V   %.1f W", menu.volts(), menu.watts()))
            : Component.translatable(KEY + (Math.abs(menu.volts()) < 1.0 && fault == DeviceFault.UNDERVOLTAGE
                ? "no_supply" : fault.name().toLowerCase(Locale.ROOT)));
        drawCentered(context, supply, imageWidth / 2, 20, ready ? 0xFF7EE787 : 0xFFFF7B72);
        for (int bay = 0; bay < BatteryChargerScreenHandler.PROPERTY_COUNT - BatteryChargerScreenHandler.PROP_BAY_AMPS_X100; bay++) {
            ItemStack cell = menu.getSlot(bay).getItem();
            if (cell.isEmpty()) {
                continue;
            }
            int x = BatteryChargerScreenHandler.BAY_X + bay * BatteryChargerScreenHandler.BAY_STEP + 8;
            double charge = BatteryCellItem.getCharge(cell);
            Component state = charge >= 1.0 ? Component.translatable(KEY + "full")
                : Component.literal(String.format(Locale.ROOT, "%d%%", (int) (charge * 100.0)));
            drawCentered(context, state, x, 56, charge >= 1.0 ? 0xFF7EE787 : 0xFFE6EDF3);
            drawCentered(context, Component.literal(String.format(Locale.ROOT, "%.2f A", menu.bayAmps(bay))), x, 67, 0xFF79C0FF);
        }
    }
}
