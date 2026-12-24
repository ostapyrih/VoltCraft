package com.ostapyrih.voltcraft.simulation.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/** Air temperature of a place: biome and height give the daily mean, the hour swings around it. */
public final class AmbientTemperature {
    /** Hot enough to weaken cables and panels, below the 55 C at which a battery pack reconnects. */
    private static final double NETHER_C = 50.0;
    private static final double TEMPERATE_BIOME = 0.8;
    /** Biome value at which rain turns to snow: 0 C. */
    private static final double SNOW_BIOME = 0.15;
    private static final double TEMPERATE_C = 20.0;
    private static final double DESERT_BIOME = 2.0;
    private static final double DESERT_C = 40.0;
    /** The game's own cooling with height, so 0 C stays at the snow line of a mountain. */
    private static final int COOLING_FROM_Y = 80;
    private static final double BIOME_PER_BLOCK = 0.00125;
    /** Dry air heats and cools about twice as much over a day as humid air. */
    private static final double HUMID_SWING_C = 5.0;
    private static final double DRY_SWING_C = 10.0;
    /** The ground damps the daily swing away over this many blocks. */
    private static final double SWING_DEPTH = 8.0;
    private static final long WARMEST_HOUR_TICK = 9000L;
    private static final double DAY_TICKS = 24000.0;

    /** Daily mean of a place and how far the hour moves it, both in C. */
    public record Air(double meanC, double swingC) {
        public double at(double dayWave) {
            return meanC + swingC * dayWave;
        }
    }

    private AmbientTemperature() {
    }

    /** What of the air at {@code pos} does not depend on the hour. */
    public static Air air(Level level, BlockPos pos) {
        if (level.dimensionType().ultraWarm()) {
            return new Air(NETHER_C, 0.0);
        }
        Biome biome = level.getBiome(pos).value();
        double swing = level.dimensionType().hasFixedTime() ? 0.0
            : (biome.hasPrecipitation() ? HUMID_SWING_C : DRY_SWING_C)
                * swingShare(level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - 1 - pos.getY());
        return new Air(fromBiome(biome.getBaseTemperature(), pos.getY()), swing);
    }

    /** Air temperature at {@code pos} right now. */
    public static double now(Level level, BlockPos pos) {
        return air(level, pos).at(dayWave(level.getDayTime()));
    }

    /** From -1 at 3 at night to 1 at 3 in the afternoon. */
    static double dayWave(long dayTime) {
        return Math.cos((dayTime - WARMEST_HOUR_TICK) / DAY_TICKS * 2.0 * Math.PI);
    }

    /** 1 at the surface, 0 from {@link #SWING_DEPTH} blocks of cover on. */
    static double swingShare(int blocksBelowSurface) {
        return Math.clamp(1.0 - blocksBelowSurface / SWING_DEPTH, 0.0, 1.0);
    }

    /** Plains (0.8) are 20 C, the snow line (0.15) is 0 C and a desert (2.0) is 40 C; linear in between and beyond. */
    static double fromBiome(double base, int y) {
        double value = base - Math.max(0, y - COOLING_FROM_Y) * BIOME_PER_BLOCK;
        double slope = value < TEMPERATE_BIOME ? TEMPERATE_C / (TEMPERATE_BIOME - SNOW_BIOME)
            : (DESERT_C - TEMPERATE_C) / (DESERT_BIOME - TEMPERATE_BIOME);
        return TEMPERATE_C + (value - TEMPERATE_BIOME) * slope;
    }
}
