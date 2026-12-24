package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Air temperature of a place, derived from the biome. */
public final class AmbientTemperature {
    /** Hot enough to weaken cables and panels, below the 55 C at which a battery pack reconnects. */
    private static final double NETHER_C = 50.0;
    private static final double TEMPERATE_BIOME = 0.8;
    /** Biome value at which rain turns to snow: 0 C. */
    private static final double SNOW_BIOME = 0.15;
    private static final double TEMPERATE_C = 20.0;
    private static final double DESERT_BIOME = 2.0;
    private static final double DESERT_C = 40.0;

    private AmbientTemperature() {
    }

    public static double at(Level level, BlockPos pos) {
        return level.dimensionType().ultraWarm() ? NETHER_C
            : fromBiome(level.getBiome(pos).value().getBaseTemperature());
    }

    /** Plains (0.8) are 20 C, the snow line (0.15) is 0 C and a desert (2.0) is 40 C; linear in between and beyond. */
    static double fromBiome(double base) {
        double slope = base < TEMPERATE_BIOME ? TEMPERATE_C / (TEMPERATE_BIOME - SNOW_BIOME)
            : (DESERT_C - TEMPERATE_C) / (DESERT_BIOME - TEMPERATE_BIOME);
        return TEMPERATE_C + (base - TEMPERATE_BIOME) * slope;
    }
}
