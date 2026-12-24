package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.block.entity.storage.BatteryBenchBlockEntity;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryBenchScreenHandler;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** A line of figures for every cell on the bench. */
public class BatteryBenchScreen extends VoltcraftHandledScreen<BatteryBenchScreenHandler> {
    private static final String KEY = "block.voltcraft.battery_bench.";
    private static final int[] COLUMNS = {38, 78, 118, 168, 196};
    private static final String[] HEADERS = {"charge", "health", "capacity", "resistance", "volts"};
    private static final int MAX_LINES = 4;

    public BatteryBenchScreen(BatteryBenchScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 232;
        this.imageHeight = BatteryBenchScreenHandler.INVENTORY_Y + 82;
        this.inventoryLabelY = BatteryBenchScreenHandler.INVENTORY_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        renderSlotWindow(context);
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        context.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFD700, false);
        context.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8B949E, false);
        if (!menu.isPowered()) {
            context.drawString(font, Component.translatable(KEY + "no_supply"), 38, 38, 0xFFFF7B72, false);
            return;
        }
        List<ItemStack> cells = BatteryBenchBlockEntity.cellsOf(menu.getSlot(0).getItem()).stream()
            .filter(stack -> !stack.isEmpty()).limit(MAX_LINES).toList();
        if (cells.isEmpty()) {
            context.drawString(font, Component.translatable(KEY + "empty"), 38, 38, 0xFF8B949E, false);
            return;
        }
        for (int i = 0; i < HEADERS.length; i++) {
            context.drawString(font, Component.translatable(KEY + HEADERS[i]), COLUMNS[i], 22, 0xFF8B949E, false);
        }
        for (int line = 0; line < cells.size(); line++) {
            ItemStack cell = cells.get(line);
            if (!(cell.getItem() instanceof BatteryCellItem item)) {
                continue;
            }
            BatteryChemistry chemistry = item.getChemistry();
            double charge = BatteryCellItem.getCharge(cell);
            double health = BatteryCellItem.getHealth(cell);
            int y = 34 + line * 11;
            figure(context, 0, y, "%.0f%%", charge * 100.0);
            context.drawString(font, String.format(Locale.ROOT, "%.0f%%", health * 100.0), COLUMNS[1], y,
                health >= 0.8 ? 0xFF7EE787 : health >= 0.5 ? 0xFFFFD33D : 0xFFFF7B72, false);
            figure(context, 2, y, "%.0f", chemistry.getCapacityAmpHours() * 1000.0 * health * charge);
            figure(context, 3, y, "%.0f", 1000.0
                * BatterySimulation.getInternalResistance(chemistry, charge, BatteryCellItem.getTemperature(cell), health));
            figure(context, 4, y, "%.2f", BatterySimulation.getOpenCircuitVoltage(chemistry, charge));
        }
        context.drawString(font, menu.amps() > 0.0
            ? Component.translatable(KEY + "charging", String.format(Locale.ROOT, "%.2f", menu.amps()), String.format(Locale.ROOT, "%.1f", menu.watts()))
            : Component.translatable(KEY + "resting"), 38, 82, 0xFF79C0FF, false);
    }

    private void figure(GuiGraphics context, int column, int y, String format, double value) {
        context.drawString(font, String.format(Locale.ROOT, format, value), COLUMNS[column], y, 0xFFE6EDF3, false);
    }
}
