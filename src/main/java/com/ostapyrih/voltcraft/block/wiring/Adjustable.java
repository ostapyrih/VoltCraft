package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.screen.handler.SettingsScreenHandler;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;

/** A block entity whose settings are changed on a small screen, step by step. The client knows them from the block entity. */
public interface Adjustable {
    record Setting(Component name, Component value) {
    }

    /** @param part which of several devices in one block; 0 for a block that is one device */
    Component settingsTitle(int part);

    List<Setting> settings(int part);

    void adjust(int part, int setting, int steps);

    static void open(Player player, BlockPos pos, int part, Component title) {
        player.openMenu(new SimpleMenuProvider((id, inventory, user) -> new SettingsScreenHandler(id, inventory, pos, part), title), buffer -> {
            buffer.writeBlockPos(pos);
            buffer.writeVarInt(part);
        });
    }
}
