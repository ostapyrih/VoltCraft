package com.ostapyrih.voltcraft.simulation.generation;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SolarTiltTest {
    private static double share(double degrees, Direction facing, double tilt, double diffuse) {
        return SolarIrradianceSimulation.beamShare(Math.toRadians(degrees), facing, tilt, diffuse, 1.0);
    }

    @Test
    void flatPanelTakesTheCosineOfTheZenith() {
        for (int hour = -90; hour <= 90; hour += 15) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                assertEquals(Math.max(0.0, Math.cos(Math.toRadians(hour))), share(hour, facing, 0.0, 0.12), 1.0e-9);
            }
        }
    }

    @Test
    void panelToTheEastGetsMoreInTheMorningAndLessInTheEvening() {
        assertEquals(1.0, share(-45.0, Direction.EAST, 45.0, 0.0), 1.0e-9);
        assertEquals(0.0, share(45.0, Direction.EAST, 45.0, 0.0), 1.0e-9);
        assertEquals(share(-45.0, Direction.EAST, 45.0, 0.12), share(45.0, Direction.WEST, 45.0, 0.12), 1.0e-9);
        assertTrue(share(-60.0, Direction.EAST, 22.5, 0.12) > share(-60.0, Direction.EAST, 0.0, 0.12));
    }

    @Test
    void sunOverheadFavoursAFlatPanelOverTheDay() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            double flat = 0.0;
            double tilted = 0.0;
            for (int hour = -90; hour <= 90; hour++) {
                flat += share(hour, facing, 0.0, 0.12);
                tilted += share(hour, facing, 45.0, 0.12);
            }
            assertTrue(tilted < flat, facing + ": " + tilted + " of " + flat);
            assertTrue(tilted > 0.5 * flat, facing + ": " + tilted + " of " + flat);
        }
    }

    @Test
    void shadeTakesTheSunAndLeavesTheSky() {
        double flat = Math.cos(Math.toRadians(30.0));
        assertEquals(0.12 * flat, SolarIrradianceSimulation.beamShare(Math.toRadians(30.0), Direction.NORTH, 0.0, 0.12, 0.0), 1.0e-9);
        assertEquals(0.56 * flat, SolarIrradianceSimulation.beamShare(Math.toRadians(30.0), Direction.NORTH, 0.0, 0.12, 0.5), 1.0e-9);
    }

    @Test
    void nothingAtNight() {
        assertEquals(0.0, share(-100.0, Direction.EAST, 45.0, 0.12));
        assertEquals(0.0, share(180.0, Direction.WEST, 45.0, 1.0));
    }
}
