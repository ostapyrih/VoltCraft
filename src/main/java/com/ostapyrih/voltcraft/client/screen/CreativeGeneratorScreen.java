package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.network.SetCreativeGeneratorPayload;
import com.ostapyrih.voltcraft.screen.handler.CreativeGeneratorScreenHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Interactive industrial laboratory control dashboard for the Creative Power Generator.
 */
public class CreativeGeneratorScreen extends VoltcraftHandledScreen<CreativeGeneratorScreenHandler> {

    private EditBox voltageField;
    private Button powerToggleButton;

    public CreativeGeneratorScreen(CreativeGeneratorScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 300;
        this.imageHeight = 210;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        // Direct Set Text Input Field + Set Button (Row 1 right side)
        this.voltageField = new EditBox(this.font, left + 196, top + 107, 50, 16, Component.literal("Voltage"));
        this.voltageField.setMaxLength(6);
        this.voltageField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getVoltage()));
        this.addRenderableWidget(this.voltageField);

        this.addRenderableWidget(Button.builder(Component.literal("Set"), b -> applyDirectVoltage())
            .bounds(left + 250, top + 107, 36, 16).build());

        // Voltage Step Adjustment Buttons (Row 2)
        this.addRenderableWidget(Button.builder(Component.literal("-10V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_DEC_10V))
            .bounds(left + 74, top + 126, 36, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("-1V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_DEC_1V))
            .bounds(left + 113, top + 126, 30, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+1V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_INC_1V))
            .bounds(left + 146, top + 126, 30, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+10V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_INC_10V))
            .bounds(left + 179, top + 126, 36, 16).build());

        // Presets Row
        this.addRenderableWidget(Button.builder(Component.literal("5V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_5V))
            .bounds(left + 54, top + 145, 28, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("12V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_12V))
            .bounds(left + 84, top + 145, 30, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("24V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_24V))
            .bounds(left + 116, top + 145, 30, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("48V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_48V))
            .bounds(left + 148, top + 145, 30, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("120V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_120V))
            .bounds(left + 180, top + 145, 34, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("230V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_230V))
            .bounds(left + 216, top + 145, 34, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("400V"), b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_V_400V))
            .bounds(left + 252, top + 145, 34, 16).build());

        // Lower Controls Row: Power Toggle, Waveform, Current Limit, Reset Energy
        this.powerToggleButton = Button.builder(
            Component.literal(this.menu.isEnabled() ? "POWER: ON" : "POWER: OFF"),
            b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_TOGGLE_POWER)
        ).bounds(left + 10, top + 168, 76, 18).build();
        this.addRenderableWidget(this.powerToggleButton);

        this.addRenderableWidget(Button.builder(
            Component.literal("Waveform"),
            b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_CYCLE_FREQ)
        ).bounds(left + 90, top + 168, 64, 18).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Current Limit"),
            b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_CYCLE_CURRENT_LIMIT)
        ).bounds(left + 158, top + 168, 70, 18).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Reset"),
            b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_RESET_ENERGY)
        ).bounds(left + 232, top + 168, 54, 18).build());

        // Secondary row: R_int
        this.addRenderableWidget(Button.builder(
            Component.literal("Internal R"),
            b -> sendButtonClick(CreativeGeneratorScreenHandler.BUTTON_CYCLE_R_INT)
        ).bounds(left + 100, top + 189, 100, 16).build());
    }

    private void applyDirectVoltage() {
        if (this.voltageField != null) {
            try {
                double val = Double.parseDouble(this.voltageField.getValue().trim().replace(',', '.'));
                PacketDistributor.sendToServer(new SetCreativeGeneratorPayload(this.menu.getPos(), val));
            } catch (NumberFormatException ignored) {
                this.voltageField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getVoltage()));
            }
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.voltageField != null && !this.voltageField.isFocused()) {
            this.voltageField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getVoltage()));
        }
        if (this.powerToggleButton != null) {
            this.powerToggleButton.setMessage(Component.literal(this.menu.isEnabled() ? "POWER: ON" : "POWER: OFF"));
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.voltageField != null && this.voltageField.isFocused() && keyCode != 256) {
            if (keyCode == 257 || keyCode == 335) { // Enter
                applyDirectVoltage();
                return true;
            }
            return this.voltageField.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {}

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        // Outer Dark Steel Bezel
        context.fill(left, top, left + this.imageWidth, top + this.imageHeight, 0xFF14171A);
        context.renderOutline(left, top, this.imageWidth, this.imageHeight, 0xFF38404A);

        // Header Title Bar
        context.fill(left + 2, top + 2, left + this.imageWidth - 2, top + 20, 0xFF1D2228);
        context.drawString(this.font, this.title, left + 8, top + 6, 0xFFFFD700, true);

        // Status LED Badge
        int badgeWidth = 68;
        int badgeHeight = 12;
        int badgeX = left + this.imageWidth - 76;
        int badgeY = top + 4;
        boolean online = this.menu.isEnabled();
        context.fill(badgeX, badgeY, badgeX + badgeWidth, badgeY + badgeHeight, online ? 0xFF2ECC71 : 0xFFE74C3C);
        context.drawCenteredString(this.font, online ? "ONLINE" : "OFFLINE", badgeX + badgeWidth / 2, badgeY + 2, 0xFFFFFFFF);

        // Column 1: EMF Setting
        renderPanelBox(context, left + 10, top + 24, 88, 76, "⚙ SETTING", 0xFF58A6FF);
        context.drawString(this.font, String.format("%.1f V", this.menu.getVoltage()), left + 16, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, this.menu.getFrequencyDisplay(), left + 16, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, String.format("R: %.3f Ω", this.menu.getInternalResistance()), left + 16, top + 70, 0xFF8B949E, false);

        // Column 2: LIVE OUTPUT
        renderPanelBox(context, left + 104, top + 24, 92, 76, "⚡ OUTPUT", 0xFF7EE787);
        context.drawString(this.font, String.format("%.2f A", this.menu.getDeliveredCurrent()), left + 110, top + 42, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f W", this.menu.getDeliveredPower()), left + 110, top + 56, 0xFF7EE787, false);
        context.drawString(this.font, String.format("Limit: %.0f A", this.menu.getMaxCurrent()), left + 110, top + 70, 0xFF8B949E, false);

        // Column 3: TOTAL ENERGY
        renderPanelBox(context, left + 202, top + 24, 88, 76, "⏱ ENERGY", 0xFFFFD700);
        context.drawString(this.font, String.format("%.3f kWh", this.menu.getTotalEnergyKwh()), left + 208, top + 42, 0xFFFFD700, false);
        context.drawString(this.font, "Ideal Source", left + 208, top + 56, 0xFF56D364, false);
        context.drawString(this.font, "Loss: ~0 W", left + 208, top + 70, 0xFF8B949E, false);

        // Control Area Separator
        context.fill(left + 10, top + 103, left + this.imageWidth - 10, top + 104, 0xFF2C343E);
        context.drawString(this.font, String.format("EMF: %.1f V", this.menu.getVoltage()), left + 14, top + 111, 0xFFFFD700, false);
        context.drawString(this.font, "Tune:", left + 14, top + 130, 0xFF8B949E, false);
        context.drawString(this.font, "Presets:", left + 10, top + 149, 0xFF8B949E, false);
    }
}
