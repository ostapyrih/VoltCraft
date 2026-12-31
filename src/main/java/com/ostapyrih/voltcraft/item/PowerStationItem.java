package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.block.portable.PortablePower;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;

/** A power station in the hand keeps its charge. The largest one is heavy. */
public class PowerStationItem extends BlockItem {
    private static final int CHECK_TICKS = 20;

    protected final PortablePower model;

    public PowerStationItem(PortablePowerBlock block, Properties settings) {
        super(block, settings.stacksTo(1));
        this.model = block.model();
    }

    private double charge(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE, model.chemistry().getFactoryCharge()), 0.0, 1.0);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (model.isHeavy() && !level.isClientSide() && level.getGameTime() % CHECK_TICKS == 0 && entity instanceof LivingEntity carrier) {
            carrier.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 2 * CHECK_TICKS, 0, true, false, true));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * charge(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        double charge = charge(stack);
        return charge > 0.6 ? 0x00FF00 : charge > 0.2 ? 0xFFFF00 : 0xFF0000;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        double charge = charge(stack);
        double health = stack.getOrDefault(VoltcraftDataComponents.BATTERY_HEALTH, 1.0);
        tooltip.add(Component.translatable("block.voltcraft.portable_power.charge", number(100.0 * charge), number(charge * health * model.wattHours()),
            number(model.wattHours())).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("block.voltcraft.portable_power.health", number(100.0 * health)).withStyle(ChatFormatting.DARK_GREEN));
        if (model.isHeavy()) {
            tooltip.add(Component.translatable("block.voltcraft.portable_power.heavy").withStyle(ChatFormatting.GRAY));
        }
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.0f", value);
    }
}
