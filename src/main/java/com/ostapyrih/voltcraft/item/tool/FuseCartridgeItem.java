package com.ostapyrih.voltcraft.item.tool;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A cartridge for the fuse box. */
public class FuseCartridgeItem extends Item {
    private final int ratedAmps;

    public FuseCartridgeItem(Properties settings, int ratedAmps) {
        super(settings);
        this.ratedAmps = ratedAmps;
    }

    public int ratedAmps() {
        return ratedAmps;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.voltcraft.fuse_cartridge.hint").withStyle(ChatFormatting.GRAY));
    }
}
