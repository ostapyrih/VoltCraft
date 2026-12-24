package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.item.VoltcraftItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Rubber gloves: in either hand they keep touch voltages up to 1000 V off, but not in water. */
public class ElectricianGlovesItem extends Item {
    private static final int SHOCKS = 250;

    public ElectricianGlovesItem(Properties settings) {
        super(settings.durability(SHOCKS));
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(VoltcraftItems.RUBBER_SHEET);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag type) {
        tooltip.add(Component.translatable("item.voltcraft.electrician_gloves.hint").withStyle(ChatFormatting.GRAY));
    }
}
