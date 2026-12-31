package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.api.item.BuiltInBattery;
import com.ostapyrih.voltcraft.api.item.RechargeableItem;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Charges phones and the like while both are in the inventory of a player. A click in the air switches it on or
 * off, a click on the ground puts it down, where it takes cables.
 */
public class PowerBankItem extends PowerStationItem implements RechargeableItem {
    private static final double CELL_VOLTS = 3.7;
    private static final double EFFICIENCY = 0.87;
    private static final int STEP_TICKS = 20;

    private final BuiltInBattery battery;

    public PowerBankItem(PortablePowerBlock block, Properties settings) {
        super(block, settings);
        this.battery = new BuiltInBattery(BuiltInBattery.Chemistry.LI_ION, model.wattHours() / CELL_VOLTS, 1);
    }

    @Override
    public BuiltInBattery builtInBattery() {
        return battery;
    }

    public static boolean isOn(ItemStack stack) {
        return stack.getOrDefault(VoltcraftDataComponents.SWITCHED_ON, false);
    }

    public static void setOn(ItemStack stack, boolean on) {
        if (on) {
            stack.set(VoltcraftDataComponents.SWITCHED_ON, true);
        } else {
            stack.remove(VoltcraftDataComponents.SWITCHED_ON);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            setOn(stack, !isOn(stack));
            player.displayClientMessage(Component.translatable("item.voltcraft.power_bank." + (isOn(stack) ? "on" : "off")), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide() || !isOn(stack) || level.getGameTime() % STEP_TICKS != 0 || !(entity instanceof Player player)) {
            return;
        }
        double left = model.usbCWatts();
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0.0; i++) {
            ItemStack other = player.getInventory().getItem(i);
            if (other.getItem() instanceof PowerBankItem || !(other.getItem() instanceof RechargeableItem device)) {
                continue;
            }
            double watts = Math.min(left, device.chargingWatts(other));
            if (watts <= 0.0) {
                continue;
            }
            if (!drainBattery(stack, watts / EFFICIENCY, STEP_TICKS)) {
                setOn(stack, false);
                return;
            }
            device.chargeBattery(other, watts, STEP_TICKS);
            left -= watts;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.voltcraft.power_bank." + (isOn(stack) ? "on" : "off"))
            .withStyle(isOn(stack) ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.voltcraft.power_bank.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
