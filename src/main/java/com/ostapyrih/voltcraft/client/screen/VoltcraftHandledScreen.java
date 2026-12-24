package com.ostapyrih.voltcraft.client.screen;

import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Shared base for VoltCraft's dark "industrial slate" machine screens: standard render
 * pass with tooltips, the framed panel box with a header rule, and button-click dispatch.
 */
public abstract class VoltcraftHandledScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

    private static final int PANEL_FILL_COLOR = 0xFF191D22;
    private static final int PANEL_BORDER_COLOR = 0xFF282E37;

    protected VoltcraftHandledScreen(T handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        this.renderTooltip(context, mouseX, mouseY);
    }

    /** Draws a filled, bordered panel with a header label and a divider under it. */
    protected void renderPanelBox(GuiGraphics context, int x, int y, int width, int height, String header, int headerColor) {
        context.fill(x, y, x + width, y + height, PANEL_FILL_COLOR);
        context.renderOutline(x, y, width, height, PANEL_BORDER_COLOR);
        context.drawString(this.font, header, x + 6, y + 4, headerColor, false);
        context.fill(x + 4, y + 14, x + width - 4, y + 15, PANEL_BORDER_COLOR);
    }

    /** Dark window background with a frame around every slot. */
    protected void renderSlotWindow(GuiGraphics context) {
        context.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF14171A);
        context.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFF38404A);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            context.fill(x, y, x + 18, y + 18, 0xFF22272E);
            context.renderOutline(x, y, 18, 18, 0xFF38404A);
        }
    }

    protected void drawCentered(GuiGraphics context, Component text, int centerX, int y, int color) {
        context.drawString(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    /** Sends a button press to the server-side screen handler's {@code onButtonClick}. */
    protected void sendButtonClick(int buttonId) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, buttonId);
        }
    }
}
