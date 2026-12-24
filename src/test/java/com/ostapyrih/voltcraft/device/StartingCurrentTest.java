package com.ostapyrih.voltcraft.device;

import java.util.List;
import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.PortStatus;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.electrical.BreakerElement;
import com.ostapyrih.voltcraft.simulation.electrical.FuseElement;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StartingCurrentTest {
    private static final double VOLTS = 230.0;

    /** Amps of the load in the given tick, on a stiff 230 V line. */
    private static double amps(DeviceElement device) {
        device.inputHz = 50.0;
        device.in = PortState.of(List.of(new PortState.Line(VOLTS, 0.0, 0.0)), new Complex[]{new Complex(VOLTS, 0.0)});
        PortStatus status = device.nextInputStatus();
        device.stageInput(status);
        Complex[][] y = {{Complex.ZERO, Complex.ZERO}, {Complex.ZERO, Complex.ZERO}};
        device.stamp(y, new Complex[]{Complex.ZERO, Complex.ZERO}, new int[]{0, 1},
            new Complex[]{new Complex(VOLTS, 0.0), Complex.ZERO}, new double[0], 100.0 * Math.PI);
        return y[0][0].re * VOLTS;
    }

    /** A 4 kW motor: 18 A running, 108 A at the start, up to speed in a second. */
    @Test
    void breakerSurvivesAMotorStartThatBlowsAFuse() {
        DeviceElement motor = new DeviceElement(InputSpec.constantPower(VOLTS, () -> 18.0 * VOLTS).ac().starting(6.0, 1.0), null);
        double thermal = 0.0;
        double fuse = 1.0;
        boolean breakerTripped = false;
        assertEquals(108.0, amps(motor), 0.5);
        for (int tick = 0; tick < 200; tick++) {
            double amps = amps(motor);
            thermal = BreakerElement.nextThermalLoad(thermal, amps, GridConstants.DT);
            breakerTripped |= BreakerElement.shouldTrip(thermal, amps);
            double over = Math.max(0.0, amps - FuseElement.RATED_CURRENT_A);
            fuse -= over * over * FuseElement.INTEGRITY_DECAY_K * GridConstants.DT;
        }
        assertEquals(18.0, amps(motor), 0.1);
        assertTrue(!breakerTripped, "breaker holds");
        assertTrue(FuseElement.blowCheck(fuse, false), "fuse blows");
    }

    @Test
    void aMotorSwitchedOffStartsAnew() {
        double[] watts = {1000.0};
        DeviceElement motor = new DeviceElement(InputSpec.constantPower(VOLTS, () -> watts[0]).ac().starting(6.0, 1.0), null);
        for (int tick = 0; tick < 40; tick++) {
            amps(motor);
        }
        assertEquals(1000.0 / VOLTS, amps(motor), 1e-6);
        watts[0] = 0.0;
        amps(motor);
        watts[0] = 1000.0;
        assertEquals(6000.0 / VOLTS, amps(motor), 1e-6);
    }
}
