package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.PhaseOrder;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PhaseOrderTest {
    private static PhaseOrder order(double volts3, double... degrees) {
        Complex[] across = new Complex[degrees.length];
        for (int i = 0; i < degrees.length; i++) {
            across[i] = Complex.polar(i == 2 ? volts3 : 230.0, Math.toRadians(degrees[i]));
        }
        return PortState.of(List.of(), across).phaseOrder();
    }

    @Test
    void swappingTwoLinesTurnsTheOrderRound() {
        assertEquals(PhaseOrder.FORWARD, order(230.0, 40.0, -80.0, 160.0));
        assertEquals(PhaseOrder.REVERSE, order(230.0, 40.0, 160.0, -80.0));
        assertEquals(PhaseOrder.NONE, order(0.0, 40.0, -80.0, 160.0));
        assertEquals(PhaseOrder.NONE, order(230.0, 40.0, 40.0, 40.0));
        assertEquals(PhaseOrder.NONE, order(230.0, 40.0));
    }
}
