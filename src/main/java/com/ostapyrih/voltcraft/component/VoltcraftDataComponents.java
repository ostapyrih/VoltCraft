package com.ostapyrih.voltcraft.component;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.BlockPos;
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

    /** The very cells inside a powered tool, with their charge, health and temperature. */
    public static final DataComponentType<ItemContainerContents> BATTERY_BAY = register("battery_bay",
        builder -> builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC)
    );

    /** Game time at which a powered tool was last used; it stays on for a while after that. */
    public static final DataComponentType<Long> TOOL_USED_AT = register("tool_used_at",
        builder -> builder.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG.cast())
    );

    /** Where a multimeter was last put to a wire. */
    public static final DataComponentType<BlockPos> PROBE_POINT = register("probe_point",
        builder -> builder.persistent(BlockPos.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodec(BlockPos.CODEC).cast()) // Nodes of thin wires lie outside the usual range.
    );

    /** A power bank that gives to the devices of its owner; absent while it is off. */
    public static final DataComponentType<Boolean> SWITCHED_ON = register("switched_on",
        builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL.cast())
    );

    /** Insulation colour of a thin wire. */
    public static final DataComponentType<WireColor> WIRE_COLOR = register("wire_color",
        builder -> builder.persistent(WireColor.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(WireColor.CODEC).cast())
    );

    /** Number on the dial of an energy meter that was taken down. */
    public static final DataComponentType<Double> METERED_WATT_HOURS = register("metered_watt_hours",
        builder -> builder.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE.cast())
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
