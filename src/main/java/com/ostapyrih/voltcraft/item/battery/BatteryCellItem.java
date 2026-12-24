package com.ostapyrih.voltcraft.item.battery;

import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Portable electrochemical battery cell carried in inventories or inserted into tools and racks.
 * Stores SoC, SOH, temperature, and chemistry via Minecraft 1.21 DataComponentTypes.
 */
public class BatteryCellItem extends Item {
    /** A bare 18650 takes about 15 minutes to follow the air: 12.5 s at 72 game seconds per second. */
    private static final double AIR_TIME_CONSTANT_S = 12.5;


    private final BatteryChemistry chemistry;

    public BatteryCellItem(Properties settings, BatteryChemistry chemistry) {
        super(settings.stacksTo(16));
        this.chemistry = chemistry;
    }

    public BatteryChemistry getChemistry() {
        return chemistry;
    }

    public static double getCharge(ItemStack stack) {
        Double val = stack.get(VoltcraftDataComponents.BATTERY_CHARGE);
        return val != null ? Math.max(0.0, Math.min(1.0, val))
            : stack.getItem() instanceof BatteryCellItem cell ? cell.chemistry.getFactoryCharge() : 1.0;
    }

    public static void setCharge(ItemStack stack, double charge) {
        stack.set(VoltcraftDataComponents.BATTERY_CHARGE, Math.max(0.0, Math.min(1.0, charge)));
    }

    public static double getHealth(ItemStack stack) {
        Double val = stack.get(VoltcraftDataComponents.BATTERY_HEALTH);
        return val != null ? Math.max(0.0, Math.min(1.0, val)) : 1.0;
    }

    public static void setHealth(ItemStack stack, double health) {
        stack.set(VoltcraftDataComponents.BATTERY_HEALTH, Math.max(0.0, Math.min(1.0, health)));
    }

    public static double getTemperature(ItemStack stack) {
        Double val = stack.get(VoltcraftDataComponents.BATTERY_TEMPERATURE);
        return val != null ? val : 20.0;
    }

    public static void setTemperature(ItemStack stack, double tempCelsius) {
        stack.set(VoltcraftDataComponents.BATTERY_TEMPERATURE, tempCelsius);
    }

    public static double getTerminalVoltage(ItemStack stack, BatteryChemistry chemistry) {
        double charge = getCharge(stack);
        if (charge <= 0.001) {
            return 0.0;
        }
        return BatterySimulation.getOpenCircuitVoltage(chemistry, charge);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        double charge = getCharge(stack);
        return (int) Math.round(charge * 13.0);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        double charge = getCharge(stack);
        if (charge > 0.6) {
            return 0x00FF00; // Green
        } else if (charge > 0.2) {
            return 0xFFFF00; // Yellow
        } else {
            return 0xFF0000; // Red
        }
    }

    /** A new temperature reading is no reason to raise the hand again. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(level instanceof ServerLevel world)) {
            return;
        }

        double temp = getTemperature(stack);

        if (world.getGameTime() % 20 == 0) {
            double air = AmbientTemperature.now(world, entity.blockPosition());
            double next = temp + (air - temp) / AIR_TIME_CONSTANT_S;
            // Whole degrees at rest, so that cells lying in one place stay stackable.
            next = Math.abs(next - air) < 1.0 ? Math.round(air) : next;
            if (next != temp) {
                temp = next;
                setTemperature(stack, temp);
            }
        }

        // Thermal runaway safety check
        if (temp >= chemistry.getThermalRunawayTempCelsius()) {
            if (entity instanceof LivingEntity living) {
                living.igniteForSeconds(5.0f);
                living.hurt(world.damageSources().onFire(), 4.0f);
            }
            world.explode(null, entity.getX(), entity.getY(), entity.getZ(), 1.5f, Level.ExplosionInteraction.MOB);
            stack.shrink(1);
        }
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        List<Component> tooltip,
        TooltipFlag type
    ) {
        super.appendHoverText(stack, context, tooltip, type);

        double charge = getCharge(stack);
        double health = getHealth(stack);
        double temp = getTemperature(stack);
        double v = charge <= 0.001 ? 0.0 : BatterySimulation.getOpenCircuitVoltage(chemistry, charge);

        tooltip.add(Component.literal("Chemistry: " + chemistry.getDisplayName()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(String.format("Voltage: %.2fV / %.2fV nom", v, chemistry.getNominalVoltage())).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(String.format("Capacity: %.0f mAh", chemistry.getCapacityMilliAmpHours())).withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal(String.format("State of Charge: %.1f%%", charge * 100.0)).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal(String.format("Health: %.1f%%", health * 100.0)).withStyle(ChatFormatting.DARK_GREEN));

        ChatFormatting tempFormat = temp > 60.0 ? ChatFormatting.RED : (temp > 40.0 ? ChatFormatting.GOLD : ChatFormatting.DARK_AQUA);
        tooltip.add(Component.literal(String.format("Temperature: %.1f°C", temp)).withStyle(tempFormat));

        if (!chemistry.isRechargeable()) {
            tooltip.add(Component.literal("Primary Cell (Single-Use)").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        }
    }
}
