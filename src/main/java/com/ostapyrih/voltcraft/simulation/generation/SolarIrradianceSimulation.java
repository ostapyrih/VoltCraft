package com.ostapyrih.voltcraft.simulation.generation;

import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlock;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * High-fidelity celestial irradiance model.
 * Computes solar flux (W/m²), angle of incidence, atmospheric attenuation, and panel electrical output.
 */
public class SolarIrradianceSimulation {

    public static final double STC_IRRADIANCE = 1000.0; // W/m² standard test conditions
    /** Beam above the atmosphere; about 950 W/m² of it reach the ground at noon. */
    public static final double SOLAR_CONSTANT = 1353.0;
    /** Share of the light that a clear sky scatters. */
    private static final double CLEAR_SKY_DIFFUSE = 0.12;
    /** Open-circuit voltage of one silicon cell, to tell how many a panel has in series. */
    private static final double CELL_VOC = 0.67;
    public static final double THERMAL_VOLTAGE = 0.026;  // V (kT/q at 300K)

    public record SolarOutput(
        double irradianceWattsPerM2,
        double electromotiveForce,
        double maxCurrentAmps,
        double internalResistanceOhms,
        double peakPowerAvailableWatts
    ) {}

    /**
     * Calculates the solar irradiance incident on a horizontal surface at the given position and world state.
     */
    public static double calculateIrradiance(ServerLevel world, BlockPos pos, SolarPanelType panelType) {
        return calculateIrradiance(world, pos, panelType, Direction.NORTH, 0.0);
    }

    /**
     * Share of the beam that a panel takes. The sun of the game goes from east over the zenith to west.
     *
     * @param hourAngle 0 at noon, negative in the morning
     * @param facing where the panel leans to
     * @param diffuse share of the light that comes from the whole sky, not from the sun
     */
    public static double beamShare(double hourAngle, Direction facing, double tiltDegrees, double diffuse) {
        double zenith = Math.cos(hourAngle);
        if (zenith <= 0.0) {
            return 0.0;
        }
        double tilt = Math.toRadians(tiltDegrees);
        double incidence = Math.max(0.0, zenith * Math.cos(tilt) - Math.sin(hourAngle) * facing.getStepX() * Math.sin(tilt));
        return (1.0 - diffuse) * incidence + diffuse * zenith * 0.5 * (1.0 + Math.cos(tilt));
    }

    /** The same on a panel that leans {@code tiltDegrees} towards {@code facing}. */
    public static double calculateIrradiance(ServerLevel world, BlockPos pos, SolarPanelType panelType, Direction facing, double tiltDegrees) {
        if (world == null) return 0.0;

        // Check vertical sky clearance
        if (!world.canSeeSky(pos.above()) || isShadedByPanel(world, pos)) {
            return 0.0;
        }

        // Celestial time: 0 = sunrise, 6000 = solar noon, 12000 = sunset, 18000 = midnight
        long timeOfDay = (world.getDayTime() % 24000L + 24000L) % 24000L;
        double angleRad = ((timeOfDay - 6000.0) / 24000.0) * 2.0 * Math.PI;
        double cosZenith = Math.cos(angleRad);

        if (cosZenith <= 0.0) {
            return 0.0; // Sun is below the horizon (night)
        }

        // Atmospheric air mass attenuation
        double airMass = 1.0 / Math.max(0.1, cosZenith);

        // Weather attenuation
        boolean isRaining = world.isRaining();
        boolean isThundering = world.isThundering();
        double diffuse = panelType == SolarPanelType.CONCENTRATOR_CPV ? 0.0 : isRaining || isThundering ? 1.0 : CLEAR_SKY_DIFFUSE;
        double beamDirect = SOLAR_CONSTANT * Math.pow(0.7, Math.pow(airMass, 0.678)) * beamShare(angleRad, facing, tiltDegrees, diffuse);
        double weatherFactor = panelType.getWeatherFactor(isRaining, isThundering);

        return Math.max(0.0, Math.min(STC_IRRADIANCE * 1.2, beamDirect * weatherFactor));
    }

    /**
     * A panel absorbs the light it converts. Its slab shape still lets vanilla sky light
     * through, so without this check a whole tower of panels would run on one block of sun.
     */
    private static boolean isShadedByPanel(ServerLevel world, BlockPos pos) {
        int top = world.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int y = pos.getY() + 1; y < top; y++) {
            if (world.getBlockState(cursor.setY(y)).getBlock() instanceof SolarPanelBlock || world.getBlockState(cursor).getBlock() instanceof FoldingPanelBlock) {
                return true;
            }
        }
        return false;
    }

    /**
     * Computes the electrical output parameters (EMF, Max Current, Internal Resistance) for a solar panel.
     */
    public static SolarOutput computeSolarOutput(SolarPanelType type, double irradiance, double ambientTempCelsius) {
        if (irradiance < 1.0) {
            return new SolarOutput(0.0, 0.0, 0.0, 1000.0, 0.0);
        }

        double gRatio = irradiance / STC_IRRADIANCE;

        // Temperature coefficient adjustment
        double tempDelta = ambientTempCelsius - 25.0;
        double tempDerating = 1.0 + (type.getTempCoefficient() * tempDelta);

        // Current scales linearly with irradiance
        double imp = type.getImp() * gRatio;

        // Every cell in series loses voltage with the logarithm of the light; heat costs voltage, not current
        double lightDrop = type.getVoc() / CELL_VOC * THERMAL_VOLTAGE * Math.log(gRatio);
        double voc = Math.max(0.0, (type.getVoc() + lightDrop) * tempDerating);
        double vmp = Math.max(0.0, (type.getVmp() + lightDrop) * tempDerating);

        // Equivalent Thevenin resistance: R_th = (Voc - Vmp) / Imp
        double rInt = Math.max(0.05, (voc - vmp) / Math.max(0.01, imp));
        double peakW = vmp * imp;

        return new SolarOutput(irradiance, voc, imp, rInt, peakW);
    }
}
