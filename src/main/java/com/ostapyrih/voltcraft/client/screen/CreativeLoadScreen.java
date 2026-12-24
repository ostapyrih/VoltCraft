package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.network.SetCreativeLoadPayload;
import com.ostapyrih.voltcraft.screen.handler.CreativeLoadScreenHandler;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic.LoadMode;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Interactive industrial laboratory control dashboard for the Creative Electrical Load.
 */
public class CreativeLoadScreen extends VoltcraftHandledScreen<CreativeLoadScreenHandler> {

    private EditBox targetField;
    private Button loadToggleButton;
    private Button[] presetButtons = new Button[5];

    public CreativeLoadScreen(CreativeLoadScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 300;
        this.imageHeight = 210;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        // Row 1: Mode Selection
        this.addRenderableWidget(Button.builder(Component.literal("Resistance (Ω)"),
            b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_MODE_RESISTANCE))
            .bounds(left + 10, top + 106, 90, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("Power (W)"),
            b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_MODE_POWER))
            .bounds(left + 104, top + 106, 70, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("Current (A)"),
            b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_MODE_CURRENT))
            .bounds(left + 178, top + 106, 70, 16).build());

        // Direct Text Input Field + Set Button
        this.targetField = new EditBox(this.font, left + 196, top + 126, 50, 16, Component.literal("Target"));
        this.targetField.setMaxLength(6);
        this.targetField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getTargetValue()));
        this.addRenderableWidget(this.targetField);

        this.addRenderableWidget(Button.builder(Component.literal("Set"), b -> applyDirectTarget())
            .bounds(left + 250, top + 126, 36, 16).build());

        // Step Adjustment Buttons
        this.addRenderableWidget(Button.builder(Component.literal("-10"), b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_DEC_LARGE))
            .bounds(left + 54, top + 126, 32, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("-1"), b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_DEC_SMALL))
            .bounds(left + 88, top + 126, 28, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("+1"), b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_INC_SMALL))
            .bounds(left + 118, top + 126, 28, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal("+10"), b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_INC_LARGE))
            .bounds(left + 148, top + 126, 32, 16).build());

        // Presets Row
        int[] presetIds = {
            CreativeLoadScreenHandler.BUTTON_PRESET_1,
            CreativeLoadScreenHandler.BUTTON_PRESET_2,
            CreativeLoadScreenHandler.BUTTON_PRESET_3,
            CreativeLoadScreenHandler.BUTTON_PRESET_4,
            CreativeLoadScreenHandler.BUTTON_PRESET_5
        };
        for (int i = 0; i < 5; i++) {
            final int id = presetIds[i];
            presetButtons[i] = Button.builder(Component.literal(getPresetLabel(i)), b -> sendButtonClick(id))
                .bounds(left + 54 + (i * 46), top + 146, 42, 16).build();
            this.addRenderableWidget(presetButtons[i]);
        }

        // Lower Controls: Toggle Load & Reset Energy
        this.loadToggleButton = Button.builder(
            Component.literal(this.menu.isEnabled() ? "LOAD: ON" : "LOAD: OFF"),
            b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_TOGGLE_LOAD)
        ).bounds(left + 10, top + 172, 80, 20).build();
        this.addRenderableWidget(this.loadToggleButton);

        this.addRenderableWidget(Button.builder(
            Component.literal("Reset Energy"),
            b -> sendButtonClick(CreativeLoadScreenHandler.BUTTON_RESET_ENERGY)
        ).bounds(left + 200, top + 172, 86, 20).build());
    }

    private String getPresetLabel(int index) {
        LoadMode mode = this.menu.getMode();
        return switch (mode) {
            case CONSTANT_RESISTANCE -> switch (index) {
                case 0 -> "1Ω";
                case 1 -> "5Ω";
                case 2 -> "10Ω";
                case 3 -> "50Ω";
                default -> "100Ω";
            };
            case CONSTANT_POWER -> switch (index) {
                case 0 -> "100W";
                case 1 -> "500W";
                case 2 -> "1kW";
                case 3 -> "2.5k";
                default -> "5kW";
            };
            case CONSTANT_CURRENT -> switch (index) {
                case 0 -> "1A";
                case 1 -> "5A";
                case 2 -> "10A";
                case 3 -> "25A";
                default -> "50A";
            };
        };
    }

    private void updatePresetLabels() {
        for (int i = 0; i < 5; i++) {
            if (presetButtons[i] != null) {
                presetButtons[i].setMessage(Component.literal(getPresetLabel(i)));
            }
        }
    }

    private void applyDirectTarget() {
        if (this.targetField != null) {
            try {
                double val = Double.parseDouble(this.targetField.getValue().trim().replace(',', '.'));
                PacketDistributor.sendToServer(new SetCreativeLoadPayload(this.menu.getPos(), val));
            } catch (NumberFormatException ignored) {
                this.targetField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getTargetValue()));
            }
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.targetField != null && !this.targetField.isFocused()) {
            this.targetField.setValue(String.format(java.util.Locale.ROOT, "%.1f", this.menu.getTargetValue()));
        }
        if (this.loadToggleButton != null) {
            this.loadToggleButton.setMessage(Component.literal(this.menu.isEnabled() ? "LOAD: ON" : "LOAD: OFF"));
        }
        updatePresetLabels();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.targetField != null && this.targetField.isFocused() && keyCode != 256) {
            if (keyCode == 257 || keyCode == 335) { // Enter
                applyDirectTarget();
                return true;
            }
            return this.targetField.keyPressed(keyCode, scanCode, modifiers);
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
        context.drawCenteredString(this.font, online ? "ACTIVE" : "DISABLED", badgeX + badgeWidth / 2, badgeY + 2, 0xFFFFFFFF);

        // Column 1: SETPOINT
        renderPanelBox(context, left + 10, top + 24, 88, 76, "⚙ SETPOINT", 0xFF58A6FF);
        context.drawString(this.font, this.menu.getTargetDisplay(), left + 16, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, this.menu.getMode().name(), left + 16, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, online ? "Drawing Power" : "Open Circuit", left + 16, top + 70, 0xFF8B949E, false);

        // Column 2: LIVE DRAW
        renderPanelBox(context, left + 104, top + 24, 92, 76, "⚡ LIVE DRAW", 0xFF7EE787);
        context.drawString(this.font, String.format("%.1f V", this.menu.getTerminalVoltage()), left + 110, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, String.format("%.2f A", this.menu.getDrawnCurrent()), left + 110, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f W", this.menu.getDissipatedPower()), left + 110, top + 70, 0xFF7EE787, false);

        // Column 3: METRICS
        renderPanelBox(context, left + 202, top + 24, 88, 76, "⏱ METRICS", 0xFFFFD700);
        context.drawString(this.font, String.format("%.3f kWh", this.menu.getTotalEnergyKwh()), left + 208, top + 42, 0xFFFFD700, false);
        double req = this.menu.getEquivalentResistance();
        String rStr = req > 9999.0 ? "Req: ∞ Ω" : String.format("Req: %.2f Ω", req);
        context.drawString(this.font, rStr, left + 208, top + 56, 0xFF7EE787, false);
        context.drawString(this.font, "PF: 1.00", left + 208, top + 70, 0xFF8B949E, false);

        // Control Area Separator
        context.fill(left + 10, top + 103, left + this.imageWidth - 10, top + 104, 0xFF2C343E);
        context.drawString(this.font, "Tune:", left + 14, top + 130, 0xFF8B949E, false);
        context.drawString(this.font, "Presets:", left + 10, top + 150, 0xFF8B949E, false);
    }
}
