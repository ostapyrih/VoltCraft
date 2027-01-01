package com.ostapyrih.voltcraft.simulation.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.electrical.TransformerElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalKernel.KernelSolveResult;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Source on one winding (nodes 0, 1), load on the other (nodes 2, 3). */
class TransformerElementTest {
    private final TransformerElement transformer = new TransformerElement();

    private void solve(boolean high, double volts, double ohms, double omega) {
        ElectricalKernel kernel = new ElectricalKernel();
        kernel.setNodeCount(4);
        kernel.setOmega(omega);
        kernel.setElements(
            List.of(new AdapterConvertersTest.TestThevenin(volts, 0.001), transformer, new AdapterConvertersTest.TestResistor(ohms)),
            List.of(new int[]{0, 1}, high ? new int[]{0, 1, 2, 3} : new int[]{2, 3, 0, 1}, new int[]{2, 3}));
        kernel.setConductors(List.of());
        KernelSolveResult result = kernel.tick();
        assertTrue(result.converged(), "residual " + result.residual());
        assertFalse(result.fallbackActive());
    }

    private double loss() {
        return transformer.watts(0) + transformer.watts(1);
    }

    @Test
    void givesItsRatioWithoutALoad() {
        solve(true, 230.0, 1e6, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(24.0, transformer.volts(1), 0.01);
        assertEquals(50.0, loss(), 0.5);
        solve(false, 24.0, 1e6, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(230.0, transformer.volts(0), 0.5);
    }

    /** Full load costs 3% in the copper and 1% in the iron, the same in both directions. */
    @Test
    void losesAsMuchAsARealOneOfItsSize() {
        solve(true, 230.0, 24.0 * 24.0 / 5000.0, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(0.04, loss() / -transformer.watts(1), 0.003);
        assertEquals(23.27, transformer.volts(1), 0.1);
        solve(false, 24.0, 230.0 * 230.0 / 5000.0, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(0.04, loss() / -transformer.watts(0), 0.003);
    }

    /** 4% impedance let 25 times the rated current through. */
    @Test
    void shortIsHeldBackByItsImpedance() {
        solve(true, 230.0, 1e-6, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(25.0 * 5000.0 / 24.0, transformer.amps(1), 300.0);
        assertEquals(transformer.amps(1) * 24.0 / 230.0, transformer.amps(0), 5.0);
    }

    @Test
    void passesNoDirectCurrent() {
        solve(true, 230.0, 10.0, 0.0);
        assertEquals(0.0, transformer.volts(1), 1e-6);
        assertEquals(0.0, transformer.amps(0), 1e-6);
    }

    @Test
    void saturatesOnTenTimesItsVoltage() {
        solve(false, 230.0, 100.0, GridConstants.AC_OMEGA_RAD_PER_S);
        assertTrue(transformer.isSaturated());
        assertEquals(0.0, transformer.volts(0), 1e-6);
    }

    @Test
    void openCutOutSeparatesTheSides() {
        transformer.stage(true, 0.0);
        solve(true, 230.0, 10.0, GridConstants.AC_OMEGA_RAD_PER_S);
        assertEquals(0.0, transformer.volts(1), 1e-6);
        assertEquals(Complex.ZERO.re, transformer.amps(0), 1e-6);
    }
}
