package com.ostapyrih.voltcraft.simulation.electrical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import org.junit.jupiter.api.Test;

class PanelModuleTest {
    /** A motor of 2.2 kW takes 10 A and starts with about seven times that. */
    @Test
    void curveBOpensOnAMotorStartAndCurveCHolds() {
        double starting = 7.0 * 13.0;
        assertTrue(PanelModule.B16.trips(PanelModule.B16.nextLoad(0.0, starting, 0.05), starting));
        double load = 0.0;
        for (int i = 0; i < 10; i++) {
            load = PanelModule.C16.nextLoad(load, starting, 0.05);
            assertFalse(PanelModule.C16.trips(load, starting), "tick " + i);
        }
    }

    @Test
    void onlyBreakersLookAtTheCurrent() {
        assertFalse(PanelModule.RESIDUAL_30.trips(0.0, 1000.0));
        assertFalse(PanelModule.VOLTAGE_RELAY.trips(0.0, 1000.0));
        assertEquals(0.03, PanelModule.RESIDUAL_30.leakageAmps());
    }

    /** At a cut in the middle of the half wave half the power is left, and the wave is 65 % off a sine. */
    @Test
    void cutWave() {
        assertEquals(Math.PI / 2.0, PhaseCut.angle(0.5), 1.0e-6);
        Waveform half = PhaseCut.shape(0.5, new Waveform(0.0, Math.sqrt(2.0)));
        assertEquals(0.65, half.distortion(), 0.01);
        assertEquals(2.0, half.crestFactor(), 0.01);
        Waveform whole = PhaseCut.shape(1.0, new Waveform(0.0, Math.sqrt(2.0)));
        assertEquals(0.0, whole.distortion(), 1.0e-3);
        assertEquals(Math.sqrt(2.0), whole.crestFactor(), 1.0e-3);
    }
}
