package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.simulation.conversion.EuConverterLogic;
import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.screen.handler.EuConverterScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Industrial slate control HUD for the 230V AC to E Rotary Energy Bridge.
 */
public class EuConverterScreen extends VoltcraftHandledScreen<EuConverterScreenHandler> {

    private Button resetTripButton;

    public EuConverterScreen(EuConverterScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 290;
        this.imageHeight = 160;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        this.resetTripButton = Button.builder(Component.literal("Reset Trip"), b -> sendButtonClick(EuConverterScreenHandler.BUTTON_RESET_TRIP)).bounds(left + 104, top + 130, 82, 18).build();
        this.addRenderableWidget(this.resetTripButton);
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.resetTripButton != null) {
            this.resetTripButton.visible = this.menu.isTripped();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {}

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        // Dark Industrial Enclosure
        context.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xFF14171A);
        context.renderOutline(left, top, this.imageWidth, this.imageHeight, 0xFF38404A);

        // Header Title Bar
        context.fill(left + 2, top + 2, left + this.imageWidth - 2, top + 20, 0xFF1D2228);
        context.drawString(this.font, Component.literal("Rotary Energy Bridge (230V AC \u2192 FE)"), left + 8, top + 6, 0xFFFFD700, true);

        // Status Badge
        int badgeWidth = 76;
        int badgeHeight = 12;
        int badgeX = left + this.imageWidth - 84;
        int badgeY = top + 4;

        boolean tripped = this.menu.isTripped();
        ElectricalState state = this.menu.getElectricalState();
        double freq = this.menu.getInputFrequency();
        double vin = this.menu.getInputVoltage();

        int badgeColor;
        String badgeText;

        if (tripped) {
            badgeColor = 0xFFE74C3C;
            badgeText = this.menu.isOverheated() ? "OVERHEATED" : "OVERVOLT";
        } else if (vin > 5.0 && freq < 40.0) {
            badgeColor = 0xFFE67E22;
            badgeText = "DC REJECT";
        } else if (state == ElectricalState.NOMINAL) {
            badgeColor = 0xFF2ECC71;
            badgeText = "CONVERTING";
        } else if (state == ElectricalState.BROWNOUT) {
            badgeColor = 0xFFF39C12;
            badgeText = "BROWNOUT";
        } else if (state == ElectricalState.SURGE) {
            badgeColor = 0xFFE74C3C;
            badgeText = "OVERVOLT";
        } else {
            badgeColor = 0xFF7F8C8D;
            badgeText = "STANDBY";
        }

        context.fill(badgeX, badgeY, badgeX + badgeWidth, badgeY + badgeHeight, badgeColor);
        context.drawCenteredString(this.font, badgeText, badgeX + badgeWidth / 2, badgeY + 2, 0xFFFFFFFF);

        // Column 1: 230V AC Input
        renderPanelBox(context, left + 10, top + 24, 88, 76, "\u25b2 230V AC IN", 0xFF58A6FF);
        context.drawString(this.font, String.format("%.1f V", vin), left + 16, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, String.format("%.2f A", this.menu.getInputCurrent()), left + 16, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f W", this.menu.getInputPower()), left + 16, top + 70, 0xFF7EE787, false);
        context.drawString(this.font, String.format("%.1f Hz AC", freq), left + 16, top + 84, 0xFF8B949E, false);

        // Column 2: Conversion Specs
        renderPanelBox(context, left + 102, top + 24, 86, 76, "\u2699 SPECS", 0xFFFFD700);
        context.drawString(this.font, "100 W = 1 FE/t", left + 108, top + 42, 0xFFFFD700, false);
        context.drawString(this.font, "207V - 253V", left + 108, top + 56, 0xFF7EE787, false);
        context.drawString(this.font, String.format("Loss %.0f W", this.menu.getLossWatts()), left + 108, top + 70, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f \u00b0C", this.menu.getTemperature()), left + 108, top + 84, 0xFF8B949E, false);

        // Column 3: E Output
        renderPanelBox(context, left + 192, top + 24, 88, 76, "\u25bc FE OUTPUT", 0xFF7EE787);
        context.drawString(this.font, String.format("%.0f / %.0f FE/t", this.menu.getEuOutputRate(), EuConverterLogic.MAX_CONTINUOUS_RATE), left + 198, top + 42, 0xFF7EE787, false);
        context.drawString(this.font, String.format("%.0f FE/s", this.menu.getEuOutputRate() * 20.0), left + 198, top + 56, 0xFF58A6FF, false);
        context.drawString(this.font, String.format("%d FE", this.menu.getStoredEu()), left + 198, top + 70, 0xFFFFD700, false);
        context.drawString(this.font, String.format("Tot: %d", this.menu.getTotalEuGenerated()), left + 198, top + 84, 0xFF8B949E, false);

        // Buffer Bar
        int barX = left + 12;
        int barY = top + 108;
        int barWidth = this.imageWidth - 24;
        int barHeight = 12;

        context.fill(barX, barY, barX + barWidth, barY + barHeight, 0xFF0D1117);
        context.renderOutline(barX, barY, barWidth, barHeight, 0xFF30363D);

        long stored = this.menu.getStoredEu();
        long cap = Math.max(1L, this.menu.getCapacityEu());
        int fillWidth = (int) Math.clamp((stored * (barWidth - 2)) / cap, 0, barWidth - 2);
        if (fillWidth > 0) {
            context.fill(barX + 1, barY + 1, barX + 1 + fillWidth, barY + barHeight - 1, 0xFF2ECC71);
        }

        String bufferLabel = String.format("FE Buffer: %d / %d FE", stored, cap);
        context.drawCenteredString(this.font, bufferLabel, barX + barWidth / 2, barY + 2, 0xFFFFFFFF);
    }
}
