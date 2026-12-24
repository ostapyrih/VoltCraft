package com.ostapyrih.voltcraft.component;

import com.mojang.serialization.Codec;
import com.ostapyrih.voltcraft.Voltcraft;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * Registry of VoltCraft custom Minecraft 1.21 DataComponentTypes.
 */
public class VoltcraftDataComponents {

    public static final DataComponentType<Double> BATTERY_CHARGE = register("battery_charge",
        builder -> builder.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE.cast())
    );

    public static final DataComponentType<Double> BATTERY_HEALTH = register("battery_health",
        builder -> builder.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE.cast())
    );

    public static final DataComponentType<Double> BATTERY_TEMPERATURE = register("battery_temperature",
        builder -> builder.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE.cast())
    );

    public static final DataComponentType<String> BATTERY_CELL_CHEMISTRY = register("battery_cell_chemistry",
        builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8.cast())
    );

    /** Game time at which the charge was last brought up to date; absent on a cell that was never in use. */
    public static final DataComponentType<Long> BATTERY_CHECKED_AT = register("battery_checked_at",
        builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG.cast())
    );

    public static final DataComponentType<BatteryBayData> BATTERY_BAY = register("battery_bay",
        builder -> builder.persistent(BatteryBayData.CODEC).networkSynchronized(BatteryBayData.PACKET_CODEC.cast())
    );

    private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> builderOperator) {
        DataComponentType.Builder<T> builder = DataComponentType.builder();
        return Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, name),
            builderOperator.apply(builder).build()
        );
    }

    public static void initialize() {
        // Loads class and registers static component types
    }
}
