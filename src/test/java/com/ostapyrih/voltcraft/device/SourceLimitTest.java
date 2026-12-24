package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.grid.CableConductorAdapter;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalKernel;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A stiff DC source works between "diode blocks" and "current limit", less than 2 V apart. */
class SourceLimitTest {
    private static final double VOLTS = 540.0;
    private static final double AMPS = 32.0;
    private static final double CABLE = 0.0034;

    @Test
    void settlesFromAnyStartUnderAnyLoad() {
        List<String> failed = new ArrayList<>();
        for (double load : new double[]{1.0, 10.0, 16.0, 17.0, 25.0, 100.0, 5000.0}) {
            for (double start = -600.0; start <= 1200.0; start += 7.3) {
                for (int plus = 0; plus < 2; plus++) {
                    solve(load, start, plus, failed);
                }
            }
        }
        assertEquals(List.of(), failed.subList(0, Math.min(8, failed.size())), failed.size() + " starts fail");
        assertTrue(failed.isEmpty());
    }

    /** A 540 V source on its load as in the game: a 230 V AC network at node 0, the DC one floating beside it. */
    private static void solve(double load, double start, int plus, List<String> failed) {
        OutputSpec spec = OutputSpec.dc(() -> VOLTS, () -> AMPS);
        DeviceElement source = new DeviceElement(null, spec);
        source.stageOutput(true);
        DeviceElement mains = new DeviceElement(null, OutputSpec.ac(() -> 230.0, () -> 26.0));
        mains.stageOutput(true);
        ElectricalKernel kernel = new ElectricalKernel();
        kernel.setNodeCount(6);
        kernel.setElements(List.of(source, mains), List.of(new int[]{2 + plus, 3 - plus}, new int[]{1, 0}));
        kernel.setElementOmega(new double[]{0.0, 100.0 * Math.PI});
        kernel.setConductors(List.of(resistor(0, 1, 50.0), resistor(2, 4, CABLE), resistor(3, 5, CABLE), resistor(4, 5, load)));
        Complex hot = new Complex(plus == 1 ? start : -start, 0.0);
        kernel.setInitialVoltage(new Complex[]{Complex.ZERO, new Complex(229.0, 0.0), Complex.ZERO, hot, Complex.ZERO, hot});
        ElectricalKernel.KernelSolveResult result = kernel.solve();
        double volts = result.voltage()[2 + plus].re - result.voltage()[3 - plus].re;
        double outside = load + 2.0 * CABLE;
        double expected = Math.min(VOLTS * outside / (outside + spec.ohms()), AMPS * outside);
        if (!result.converged() || Math.abs(volts - expected) > 0.02 * expected) {
            failed.add(load + " ohm from " + start + " V: " + volts + " instead of " + expected);
        }
    }

    private static Conductor resistor(int a, int b, double ohms) {
        return CableConductorAdapter.cableLink(a, b, ohms, null, BlockPos.ZERO, BlockPos.ZERO.above(), null, 1.0, 20.0);
    }
}
