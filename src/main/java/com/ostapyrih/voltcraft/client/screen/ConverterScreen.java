package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.network.ResetConverterTripPayload;
import com.ostapyrih.voltcraft.network.SetConverterInputVoltagePayload;
import com.ostapyrih.voltcraft.network.SetConverterVoltagePayload;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Modern industrial instrument dashboard screen for power converters, inverters, transformers, rectifiers, and MPPT chargers.
 * Wide ergonomic HUD layout with live telemetry panels, discrete voltage presets for DC-DC converters,
 * nominal DC input selection for inverters, battery bank presets for MPPT charge controllers, and protection reset control.
 */
public class ConverterScreen extends VoltcraftHandledScreen<ConverterScreenHandler> {

    private Button preset5Btn;
    private Button preset12Btn;
    private Button preset24Btn;
    private Button preset48Btn;

    private Button in12Btn;
    private Button in24Btn;
    private Button in48Btn;

    private Button resetTripButton;

    private int currentTypeKind = -1;
    private boolean ownBank;
    private boolean controlsInitialized = false;

    public ConverterScreen(ConverterScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 300;
        this.imageHeight = 208;
    }

    @Override
    protected void init() {
        super.init();
        rebuildControls();
    }

    private void rebuildControls() {
        this.clearWidgets();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        int type = this.menu.getTypeKind();
        this.currentTypeKind = type;
        this.ownBank = this.menu.findsBankItself();

        if (type == 0) {
            // DC-DC Converters: Exclusive preset voltage selections (5V, 12V, 24V, 48V)
            this.preset5Btn = Button.builder(Component.literal("5V"), b -> setPresetVoltage(5.0, ConverterScreenHandler.BUTTON_PRESET_5V))
                .bounds(left + 24, top + 128, 58, 22).build();
            this.addRenderableWidget(this.preset5Btn);

            this.preset12Btn = Button.builder(Component.literal("12V"), b -> setPresetVoltage(12.0, ConverterScreenHandler.BUTTON_PRESET_12V))
                .bounds(left + 88, top + 128, 58, 22).build();
            this.addRenderableWidget(this.preset12Btn);

            this.preset24Btn = Button.builder(Component.literal("24V"), b -> setPresetVoltage(24.0, ConverterScreenHandler.BUTTON_PRESET_24V))
                .bounds(left + 152, top + 128, 58, 22).build();
            this.addRenderableWidget(this.preset24Btn);

            this.preset48Btn = Button.builder(Component.literal("48V"), b -> setPresetVoltage(48.0, ConverterScreenHandler.BUTTON_PRESET_48V))
                .bounds(left + 216, top + 128, 58, 22).build();
            this.addRenderableWidget(this.preset48Btn);
        } else if (type == 1 && !this.menu.findsBankItself()) {
            // DC-AC Inverters: Nominal DC input standard selection (12V, 24V, 48V)
            this.in12Btn = Button.builder(Component.literal("12V In"), b -> setInverterInput(12.0, ConverterScreenHandler.BUTTON_INVERTER_IN_12V))
                .bounds(left + 30, top + 128, 74, 22).build();
            this.addRenderableWidget(this.in12Btn);

            this.in24Btn = Button.builder(Component.literal("24V In"), b -> setInverterInput(24.0, ConverterScreenHandler.BUTTON_INVERTER_IN_24V))
                .bounds(left + 112, top + 128, 74, 22).build();
            this.addRenderableWidget(this.in24Btn);

            this.in48Btn = Button.builder(Component.literal("48V In"), b -> setInverterInput(48.0, ConverterScreenHandler.BUTTON_INVERTER_IN_48V))
                .bounds(left + 194, top + 128, 74, 22).build();
            this.addRenderableWidget(this.in48Btn);
        } else if (type == ConverterScreenHandler.TYPE_CHARGE_CONTROLLER) {
            // MPPT Solar Charge Controller: Battery Bank presets (12V Bank, 24V Bank, 48V Bank)
            this.preset12Btn = Button.builder(Component.literal("12V Bank"), b -> setPresetVoltage(12.0, ConverterScreenHandler.BUTTON_PRESET_12V))
                .bounds(left + 30, top + 128, 74, 22).build();
            this.addRenderableWidget(this.preset12Btn);

            this.preset24Btn = Button.builder(Component.literal("24V Bank"), b -> setPresetVoltage(24.0, ConverterScreenHandler.BUTTON_PRESET_24V))
                .bounds(left + 112, top + 128, 74, 22).build();
            this.addRenderableWidget(this.preset24Btn);

            this.preset48Btn = Button.builder(Component.literal("48V Bank"), b -> setPresetVoltage(48.0, ConverterScreenHandler.BUTTON_PRESET_48V))
                .bounds(left + 194, top + 128, 74, 22).build();
            this.addRenderableWidget(this.preset48Btn);
        }

        // Protection Trip Reset Button
        this.resetTripButton = Button.builder(Component.literal("RESET TRIP"), b -> {
            PacketDistributor.sendToServer(new ResetConverterTripPayload(this.menu.getPos()));
            sendButtonClick(ConverterScreenHandler.BUTTON_RESET_TRIP);
        }).bounds(left + 75, top + 160, 150, 20).build();
        this.addRenderableWidget(this.resetTripButton);

        updatePresetButtonLabels();
        this.controlsInitialized = true;
    }

    private void setPresetVoltage(double val, int buttonId) {
        PacketDistributor.sendToServer(new SetConverterVoltagePayload(this.menu.getPos(), val));
        sendButtonClick(buttonId);
        this.menu.setTargetVoltageLocal(val);
        updatePresetButtonLabels();
    }

    private void setInverterInput(double val, int buttonId) {
        PacketDistributor.sendToServer(new SetConverterInputVoltagePayload(this.menu.getPos(), val));
        sendButtonClick(buttonId);
        this.menu.setNominalInputVoltageLocal(val);
        updatePresetButtonLabels();
    }

    private void updatePresetButtonLabels() {
        if (this.menu.getTypeKind() == 0) {
            int target = (int) Math.round(this.menu.getTargetVoltage());
            if (preset5Btn != null) preset5Btn.setMessage(Component.literal(target == 5 ? "► 5V ◄" : "5V"));
            if (preset12Btn != null) preset12Btn.setMessage(Component.literal(target == 12 ? "► 12V ◄" : "12V"));
            if (preset24Btn != null) preset24Btn.setMessage(Component.literal(target == 24 ? "► 24V ◄" : "24V"));
            if (preset48Btn != null) preset48Btn.setMessage(Component.literal(target == 48 ? "► 48V ◄" : "48V"));
        } else if (this.menu.getTypeKind() == 1) {
            int nom = (int) Math.round(this.menu.getNominalInputVoltage());
            if (in12Btn != null) in12Btn.setMessage(Component.literal(nom == 12 ? "► 12V In ◄" : "12V In"));
            if (in24Btn != null) in24Btn.setMessage(Component.literal(nom == 24 ? "► 24V In ◄" : "24V In"));
            if (in48Btn != null) in48Btn.setMessage(Component.literal(nom == 48 ? "► 48V In ◄" : "48V In"));
        } else if (this.menu.getTypeKind() == ConverterScreenHandler.TYPE_CHARGE_CONTROLLER) {
            int target = (int) Math.round(this.menu.getTargetVoltage());
            if (preset12Btn != null) preset12Btn.setMessage(Component.literal(target == 12 ? "► 12V Bank ◄" : "12V Bank"));
            if (preset24Btn != null) preset24Btn.setMessage(Component.literal(target == 24 ? "► 24V Bank ◄" : "24V Bank"));
            if (preset48Btn != null) preset48Btn.setMessage(Component.literal(target == 48 ? "► 48V Bank ◄" : "48V Bank"));
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (!controlsInitialized || this.currentTypeKind != this.menu.getTypeKind() || this.ownBank != this.menu.findsBankItself()) {
            rebuildControls();
        } else {
            updatePresetButtonLabels();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        // Suppress default slot/inventory text
    }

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
        renderStatusBadge(context, left + this.imageWidth - 76, top + 4);

        // Column 1: INPUT Telemetry
        renderPanelBox(context, left + 10, top + 24, 88, 76, this.menu.isCharging() ? "▼ BATT" : "▲ INPUT", 0xFF58A6FF);
        drawSide(context, this.menu.getInputPortDirection(), left + 98, top + 28);
        context.drawString(this.font, String.format("%.1f V", this.menu.getInputVoltage()), left + 16, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, String.format("%.2f A", this.menu.getInputCurrent()), left + 16, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f W", this.menu.getInputPower()), left + 16, top + 70, 0xFF7EE787, false);

        // Column 2: SYSTEM Telemetry
        renderPanelBox(context, left + 104, top + 24, 92, 76, "⚙ SYSTEM", 0xFFE6EDF3);
        String modeName = switch (this.menu.getTypeKind()) {
            case 0 -> "DC Converter";
            case 1 -> this.menu.isCharging() ? "Charging" : this.menu.isGridTie() ? "Grid-Tie Inv" : "AC Inverter";
            case 2 -> "Transformer";
            case 3 -> "AC Rectifier";
            case ConverterScreenHandler.TYPE_CHARGE_CONTROLLER -> "MPPT Charger";
            default -> "Converter";
        };
        context.drawString(this.font, modeName, left + 110, top + 40, 0xFFF0F6FC, false);

        double eff = this.menu.getEfficiency();
        context.drawString(this.font, String.format("Eff: %.1f%%", eff), left + 110, top + 52, 0xFF56D364, false);

        double temp = this.menu.getTemperature();
        int tempColor = temp > 80.0 ? 0xFFFF7B72 : (temp > 50.0 ? 0xFFF1C40F : 0xFF7EE787);
        context.drawString(this.font, String.format("T: %.1f°C", temp), left + 110, top + 64, tempColor, false);

        if (this.menu.getTypeKind() == 1 || this.menu.getTypeKind() == 2) {
            context.drawString(this.font, String.format("THD: %.1f%%", this.menu.getTHD()), left + 110, top + 76, 0xFF8B949E, false);
        }

        // Column 3: OUTPUT Telemetry
        renderPanelBox(context, left + 202, top + 24, 88, 76, this.menu.isCharging() ? "▲ GRID" : "▼ OUTPUT", 0xFF7EE787);
        drawSide(context, this.menu.getOutputPortDirection(), left + 290, top + 28);
        context.drawString(this.font, String.format("%.1f V", this.menu.getOutputVoltage()), left + 208, top + 42, 0xFF58A6FF, false);
        context.drawString(this.font, String.format("%.2f A", this.menu.getOutputCurrent()), left + 208, top + 56, 0xFFFFA657, false);
        context.drawString(this.font, String.format("%.1f W", this.menu.getOutputPower()), left + 208, top + 70, 0xFF7EE787, false);

        // Control Area Divider
        context.fill(left + 10, top + 104, left + this.imageWidth - 10, top + 105, 0xFF2C343E);

        if (this.menu.getTypeKind() == 0) {
            context.drawString(this.font, "Output Preset:", left + 16, top + 114, 0xFF8B949E, false);
            context.drawString(this.font, String.format("%.1f V DC", this.menu.getTargetVoltage()), left + 100, top + 114, 0xFFFFD700, false);
        } else if (this.menu.getTypeKind() == ConverterScreenHandler.TYPE_TRANSFORMER) {
            boolean up = this.menu.getInputVoltage() < this.menu.getOutputVoltage();
            context.drawString(this.font, "Windings:", left + 16, top + 114, 0xFF8B949E, false);
            context.drawString(this.font, "230V AC <-> 24V AC", left + 100, top + 114, 0xFFFFD700, false);
            context.drawString(this.font, "Now:", left + 16, top + 128, 0xFF8B949E, false);
            context.drawString(this.font, this.menu.getInputVoltage() < 1.0 ? "no AC on either side"
                : up ? "24V side feeds, steps up" : "230V side feeds, steps down", left + 100, top + 128, 0xFFE6EDF3, false);
        } else if (this.menu.getTypeKind() == 1) {
            int nom = (int) Math.round(this.menu.getNominalInputVoltage());
            double minIn = nom <= 15 ? 10.0 : (nom <= 30 ? 20.0 : 40.0);
            double maxIn = nom <= 15 ? 16.5 : (nom <= 30 ? 33.0 : 66.0);
            double volts = this.menu.getInputVoltage();
            context.drawString(this.font, this.ownBank ? "Battery:" : "DC Input Mode:", left + 16, top + 114, 0xFF8B949E, false);
            if (this.ownBank) {
                context.drawString(this.font, volts < 1.0 ? "not connected" : volts < minIn ? "too low, charge it" : volts > maxIn ? "too high"
                    : "found by itself", left + 100, top + 128, volts < minIn || volts > maxIn ? 0xFFFF7B72 : 0xFFE6EDF3, false);
            }
            context.drawString(this.font, String.format("%dV DC (%.0fV-%.0fV)", nom, minIn, maxIn), left + 100, top + 114, 0xFFFFD700, false);
        } else if (this.menu.getTypeKind() == ConverterScreenHandler.TYPE_CHARGE_CONTROLLER) {
            int bank = (int) Math.round(this.menu.getTargetVoltage());
            context.drawString(this.font, "Battery Bank:", left + 16, top + 114, 0xFF8B949E, false);
            context.drawString(this.font, String.format("%dV Nominal Bank", bank), left + 100, top + 114, 0xFFFFD700, false);
        }

        // Trip Status Banner
        if (this.menu.isTripped()) {
            context.fill(left + 10, top + 185, left + this.imageWidth - 10, top + 198, 0x44FF3333);
            context.drawCenteredString(this.font, "⚠ PROTECTION TRIP ACTIVE", left + this.imageWidth / 2, top + 187, 0xFFFF3333);
        }
    }

    private void drawSide(GuiGraphics context, Direction side, int right, int y) {
        String name = side.getSerializedName().toUpperCase(Locale.ROOT);
        context.drawString(this.font, name, right - 4 - this.font.width(name), y, 0xFF8B949E, false);
    }

    private void renderStatusBadge(GuiGraphics context, int x, int y) {
        int badgeWidth = 68;
        int badgeHeight = 12;

        if (this.menu.isTripped()) {
            context.fill(x, y, x + badgeWidth, y + badgeHeight, 0xFFE74C3C);
            context.drawCenteredString(this.font, "TRIPPED", x + badgeWidth / 2, y + 2, 0xFFFFFFFF);
            return;
        }

        ElectricalState state = this.menu.getElectricalState();
        int color = switch (state) {
            case NOMINAL -> 0xFF2ECC71;
            case BROWNOUT -> 0xFFF1C40F;
            case SURGE -> 0xFFE67E22;
            case DESTROYED -> 0xFFE74C3C;
            case OFF -> 0xFF636E72;
        };

        context.fill(x, y, x + badgeWidth, y + badgeHeight, color);
        context.drawCenteredString(this.font, state.name(), x + badgeWidth / 2, y + 2, 0xFFFFFFFF);
    }
}
