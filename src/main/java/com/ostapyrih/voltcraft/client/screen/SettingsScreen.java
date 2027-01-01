package com.ostapyrih.voltcraft.client.screen;

import com.ostapyrih.voltcraft.block.wiring.Adjustable;
import com.ostapyrih.voltcraft.screen.handler.SettingsScreenHandler;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** One line with four buttons for every setting. */
public class SettingsScreen extends VoltcraftHandledScreen<SettingsScreenHandler> {
    private static final int LINE = 22;
    private static final int TOP = 24;
    private static final int BUTTON = 18;
    private static final int LABEL_WIDTH = 104;
    private static final int VALUE_WIDTH = 54;

    public SettingsScreen(SettingsScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 252;
        this.imageHeight = TOP + LINE * lines().size() + 6;
    }

    private List<Adjustable.Setting> lines() {
        Adjustable device = menu.device();
        return device != null ? device.settings(menu.part()) : List.of();
    }

    @Override
    protected void init() {
        super.init();
        String[] words = {"\u00AB", "-", "+", "\u00BB"};
        for (int line = 0; line < lines().size(); line++) {
            for (int i = 0; i < words.length; i++) {
                int id = line * words.length + i;
                int x = leftPos + 8 + LABEL_WIDTH + i * (BUTTON + 1) + (i >= 2 ? VALUE_WIDTH : 0);
                addRenderableWidget(Button.builder(Component.literal(words[i]), button -> sendButtonClick(id))
                    .bounds(x, topPos + TOP + line * LINE, BUTTON, BUTTON).build());
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        renderPanelBox(graphics, leftPos, topPos, imageWidth, imageHeight, title.getString(), 0xFFE6EDF3);
        List<Adjustable.Setting> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            int y = topPos + TOP + i * LINE + 5;
            graphics.drawString(font, lines.get(i).name(), leftPos + 8, y, 0xFFB6C2CF, false);
            drawCentered(graphics, lines.get(i).value(), leftPos + 8 + LABEL_WIDTH + 2 * (BUTTON + 1) + VALUE_WIDTH / 2, y, 0xFFFFFFFF);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }
}
