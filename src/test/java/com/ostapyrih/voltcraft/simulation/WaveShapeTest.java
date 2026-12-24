package com.ostapyrih.voltcraft.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.conversion.InverterType;
import com.ostapyrih.voltcraft.simulation.electrical.WaveShape;
import org.junit.jupiter.api.Test;

/** The curve on the oscilloscope has the RMS value and the peak of the voltage it stands for. */
class WaveShapeTest {
    private static final int STEPS = 20000;

    private static void check(Waveform waveform, double peakTolerance) {
        double squares = 0.0;
        double mean = 0.0;
        double peak = 0.0;
        for (int i = 0; i < STEPS; i++) {
            double value = WaveShape.ac(waveform, (i + 0.5) / STEPS);
            squares += value * value / STEPS;
            mean += value / STEPS;
            peak = Math.max(peak, value);
        }
        assertEquals(1.0, Math.sqrt(squares), 0.005, "RMS of " + waveform);
        assertEquals(0.0, mean, 1e-6, "no DC part in " + waveform);
        assertEquals(waveform.crestFactor(), peak, peakTolerance, "peak of " + waveform);
    }

    @Test
    void curvesMatchTheirFigures() {
        check(Waveform.SINE, 0.05);
        for (InverterType type : InverterType.values()) {
            check(type.getWaveform(), 0.05);
        }
    }

    @Test
    void rippleIsOneVoltPeakToPeak() {
        double min = 1.0;
        double max = -1.0;
        for (int i = 0; i <= STEPS; i++) {
            min = Math.min(min, WaveShape.ripple((double) i / STEPS));
            max = Math.max(max, WaveShape.ripple((double) i / STEPS));
        }
        assertEquals(1.0, max - min, 1e-3);
    }
}
