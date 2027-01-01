package com.ostapyrih.voltcraft.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.conversion.InverterType;
import com.ostapyrih.voltcraft.simulation.conversion.RectifierType;
import com.ostapyrih.voltcraft.simulation.electrical.TransformerElement;
import org.junit.jupiter.api.Test;

class WaveformTest {

    /** Distortion and crest factor must describe the same wave: both follow from sampling it. */
    @Test
    void inverterFiguresMatchTheirWave() {
        check(InverterType.MODIFIED_SINE, Math.toRadians(133.6));
    }

    /** Three-level wave: on for {@code conduction} radians of every half period. */
    private static void check(InverterType type, double conduction) {
        int n = 100_000;
        double square = 0.0;
        double fundamental = 0.0;
        for (int i = 0; i < n; i++) {
            double x = Math.PI * (i + 0.5) / n;
            double v = Math.abs(x - Math.PI / 2.0) <= conduction / 2.0 ? 1.0 : 0.0;
            square += v * v / n;
            fundamental += 2.0 * v * Math.sin(x) / n;
        }
        double distortion = Math.sqrt(square / (fundamental * fundamental / 2.0) - 1.0);
        Waveform wave = type.getWaveform();
        assertEquals(distortion, wave.distortion(), 0.005, type + " distortion");
        assertEquals(1.0 / Math.sqrt(square), wave.crestFactor(), 0.005, type + " crest factor");
    }

    @Test
    void rectifierChargesToThePeak() {
        assertEquals(323.9, dc(InverterType.PURE_SINE.getWaveform()), 0.1);
        assertEquals(265.4, dc(InverterType.MODIFIED_SINE.getWaveform()), 0.1);
        assertEquals(228.6, dc(Waveform.DC), 0.1, "direct current has no higher peak");
    }

    private static double dc(Waveform wave) {
        return RectifierType.BRIDGE.calculateDcVoltage(230.0, wave.crestFactor());
    }

    @Test
    void distortionCostsTransformerEfficiency() {
        assertEquals(1.0, TransformerElement.lossFactor(0.0), 1e-9);
        double modified = TransformerElement.lossFactor(InverterType.MODIFIED_SINE.getWaveform().distortion());
        double square = TransformerElement.lossFactor(0.48);
        assertTrue(square > modified && modified > 1.0);
        assertEquals(1.46, square, 0.01, "loss ratio");
    }
}
