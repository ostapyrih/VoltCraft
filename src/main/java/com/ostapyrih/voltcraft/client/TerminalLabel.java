package com.ostapyrih.voltcraft.client;

import net.minecraft.network.chat.MutableComponent;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.EnergyMeterBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.ostapyrih.voltcraft.block.wiring.PanelBlock;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.item.tool.InstrumentItem;
import com.ostapyrih.voltcraft.item.tool.WireStripperItem;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;


/** Names the terminal under the crosshair while the player holds a cable, switchgear, an instrument or pliers. */
public final class TerminalLabel {
    private static final int CLAMP = 0xFF8B949E;
    private static final String KEY = "voltcraft.terminal.";

    private TerminalLabel() {
    }

    private static Component text(DeviceTerminal terminal) {
        Component name = terminal.role().text();
        return switch (terminal.port()) {
            case ONLY -> name;
            case INPUT -> Component.translatable(KEY + "in", name);
            case OUTPUT -> Component.translatable(KEY + "out", name);
            case HIGH -> Component.translatable(KEY + "high", name);
            case LOW -> Component.translatable(KEY + "low", name);
        };
    }

    private static boolean isWiringTool(ItemStack stack) {
        return stack.getItem() instanceof InstrumentItem || stack.getItem() instanceof WireStripperItem || stack.getItem() instanceof WireItem
            || stack.getItem() instanceof BlockItem item && item.getBlock() instanceof AbstractGridBlock;
    }

    /** Colour of the insulator on the block. */
    private static int color(TerminalRole role) {
        return switch (role) {
            case POSITIVE, POSITIVE_OR_LIVE, ENERGY -> 0xFFC8322B;
            case NEGATIVE, NEGATIVE_OR_NEUTRAL -> 0xFF1B1B1F;
            case LIVE, LINE_1 -> 0xFF8A4A1F;
            case LINE_2 -> 0xFF1B1B1F;
            case NEUTRAL -> 0xFF2F62C9;
            case CONTACT, LINE_3 -> 0xFF8B949E;
        };
    }

    /** What sits in a place of a modular panel, or what the place is for. */
    private static void module(GuiGraphics graphics, ModularPanelBlock panel, ModularPanelBlockEntity devices, int place) {
        PanelModule module = devices.module(place);
        int chain = panel.chainOf(place);
        MutableComponent where = chain == 0 ? Component.translatable("voltcraft.modular_panel.main")
            : Component.translatable("voltcraft.modular_panel.group." + chain);
        if (module == null) {
            draw(graphics, where.append(": ").append(Component.translatable("voltcraft.modular_panel.place")), CLAMP);
            return;
        }
        boolean on = devices.isClosed(place);
        Component word = devices.secondsLeft(place) > 0 ? Component.translatable("voltcraft.voltage_relay.waits", devices.shownVolts(place), devices.secondsLeft(place))
            : module == PanelModule.VOLTAGE_RELAY ? Component.translatable("voltcraft.voltage_relay." + (on ? "on" : "off"), devices.shownVolts(place))
            : Component.translatable("voltcraft.panel." + (on ? "on" : devices.isTripped(place) ? "tripped" : "off"));
        draw(graphics, where.append(", ").append(Component.translatable("voltcraft.module." + module.getSerializedName())).append(": ").append(word),
            on ? 0xFF3FA34D : 0xFFC8322B);
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null
            || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != BlockHitResult.Type.BLOCK) {
            return;
        }
        BlockState state = minecraft.level.getBlockState(hit.getBlockPos());
        if (state.getBlock() instanceof PanelBlock) {
            int breaker = PanelBlock.breakerAt(state, hit.getBlockPos(), hit.getLocation());
            boolean on = state.getValue(PanelBlock.BREAKERS.get(breaker));
            Component word = Component.translatable("voltcraft.panel." + (on ? "on" : "off"));
            draw(graphics, breaker == 0 ? Component.translatable("voltcraft.panel.main", word)
                : Component.translatable("voltcraft.panel.group", breaker, word), on ? 0xFF3FA34D : 0xFFC8322B);
            return;
        }
        if (state.getBlock() instanceof ModularPanelBlock panel && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof ModularPanelBlockEntity devices) {
            module(graphics, panel, devices, panel.placeAt(state, hit.getBlockPos(), hit.getLocation()));
            return;
        }
        if (!isWiringTool(player.getMainHandItem()) && !isWiringTool(player.getOffhandItem())) {
            return;
        }
        if (state.getBlock() instanceof FixtureBlock fixture && !(fixture instanceof EnergyMeterBlock)) {
            WireColor clamp = fixture.clampAt(state, hit.getBlockPos(), hit.getLocation());
            if (clamp != null) {
                draw(graphics, fixture.clampName(clamp), CLAMP);
            }
            return;
        }
        DeviceTerminal terminal = DeviceTerminal.at(GridDevices.of(minecraft.level.getBlockEntity(hit.getBlockPos())), hit.getDirection(), hit.getLocation());
        if (terminal == null) {
            return;
        }
        draw(graphics, text(terminal), color(terminal.role()));
    }

    private static void draw(GuiGraphics graphics, Component text, int color) {
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.font.width(text) + 11;
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 + 12;
        graphics.fill(x - 3, y - 3, x + width + 3, y + 10, 0x90000000);
        graphics.fill(x, y, x + 7, y + 7, 0xFFE6EDF3);
        graphics.fill(x + 1, y + 1, x + 6, y + 6, color);
        graphics.fill(x + 2, y + 2, x + 5, y + 5, 0xFFC79A4B);
        graphics.drawString(minecraft.font, text, x + 11, y, 0xFFFFFFFF);
    }
}
