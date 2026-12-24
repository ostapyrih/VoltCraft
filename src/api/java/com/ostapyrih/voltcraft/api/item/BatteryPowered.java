package com.ostapyrih.voltcraft.api.item;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by an item that runs on loose VoltCraft cells. The cells live in the item stack; the item
 * must not stack. All of {@code ticks} below are counted at {@link VoltcraftApi#TIME_SCALE}.
 */
public interface BatteryPowered {
    BatteryBaySpec batteryBay();

    /** Whether the cells can run the tool for {@code ticks} more. */
    default BatteryBaySpec.Status batteryStatus(ItemStack tool, int ticks) {
        return VoltcraftApi.provider().bayStatus(tool, batteryBay(), batteryBay().watts(), seconds(ticks));
    }

    /** Voltage of the cells under the tool's own load. */
    default double batteryVolts(ItemStack tool) {
        return VoltcraftApi.provider().bayVolts(tool, batteryBay(), batteryBay().watts());
    }

    /** Charge of the weakest cell, 0 to 1. */
    default double batteryCharge(ItemStack tool) {
        return VoltcraftApi.provider().bayCharge(tool, batteryBay());
    }

    /** Takes {@code watts} for {@code ticks} out of the cells. Server only. */
    default void drainBattery(ItemStack tool, double watts, int ticks) {
        VoltcraftApi.provider().drainBay(tool, batteryBay(), watts, seconds(ticks));
    }

    /** Opens the window in which the player swaps the cells of the tool in {@code hand}. */
    default void openBatteryBay(Player player, InteractionHand hand) {
        VoltcraftApi.provider().openBay(player, hand);
    }

    private static double seconds(int ticks) {
        return ticks * VoltcraftApi.TICK_SECONDS * VoltcraftApi.TIME_SCALE;
    }
}
