package com.ostapyrih.voltcraft.api.item;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by an item with a {@link BuiltInBattery}. Charge and wear live in the item stack; the item
 * must not stack. A new one comes 30% charged. Ticks are counted at {@link VoltcraftApi#TIME_SCALE}.
 *
 * <p>A charging dock is an ordinary device with a constant-power input: it asks for
 * {@link #chargingWatts} and hands what its {@code reading()} says to {@link #chargeBattery}.</p>
 */
public interface RechargeableItem {
    BuiltInBattery builtInBattery();

    /** 0 to 1. */
    default double batteryCharge(ItemStack stack) {
        return VoltcraftApi.provider().packCharge(stack);
    }

    /** Capacity left after wear, 0 to 1. */
    default double batteryHealth(ItemStack stack) {
        return VoltcraftApi.provider().packHealth(stack);
    }

    /** Voltage while {@code watts} are drawn; 0 when the pack is empty. */
    default double batteryVolts(ItemStack stack, double watts) {
        return VoltcraftApi.provider().packVolts(stack, builtInBattery(), watts);
    }

    /** Takes {@code watts} for {@code ticks}. False when the pack cannot give that any more. Server only. */
    default boolean drainBattery(ItemStack stack, double watts, int ticks) {
        return VoltcraftApi.provider().drainPack(stack, builtInBattery(), watts, seconds(ticks));
    }

    /** Power the pack takes from a charger now; it falls near the end and is 0 when full. */
    default double chargingWatts(ItemStack stack) {
        return VoltcraftApi.provider().packChargingWatts(stack, builtInBattery());
    }

    /** Charges with at most {@code watts} for {@code ticks} and returns the watts really taken. Server only. */
    default double chargeBattery(ItemStack stack, double watts, int ticks) {
        return VoltcraftApi.provider().chargePack(stack, builtInBattery(), watts, seconds(ticks));
    }

    private static double seconds(int ticks) {
        return ticks * VoltcraftApi.TICK_SECONDS * VoltcraftApi.TIME_SCALE;
    }
}
