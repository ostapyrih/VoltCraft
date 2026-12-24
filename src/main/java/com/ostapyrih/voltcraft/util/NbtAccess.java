package com.ostapyrih.voltcraft.util;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/** Typed NBT reads with an explicit default for keys that are missing or of another type. */
public final class NbtAccess {

    private static final Codec<List<Double>> DOUBLES = Codec.DOUBLE.listOf();

    private NbtAccess() {
    }

    public static double getDouble(CompoundTag tag, String key, double fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : fallback;
    }

    public static int getInt(CompoundTag tag, String key, int fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : fallback;
    }

    public static long getLong(CompoundTag tag, String key, long fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : fallback;
    }

    public static boolean getBoolean(CompoundTag tag, String key, boolean fallback) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback;
    }

    public static String getString(CompoundTag tag, String key, String fallback) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : fallback;
    }

    public static List<Double> getDoubles(CompoundTag tag, String key) {
        Tag value = tag.get(key);
        return value == null ? List.of() : DOUBLES.parse(NbtOps.INSTANCE, value).result().orElse(List.of());
    }

    public static void putDoubles(CompoundTag tag, String key, List<Double> values) {
        tag.put(key, DOUBLES.encodeStart(NbtOps.INSTANCE, values).getOrThrow());
    }
}
