package com.ostapyrih.voltcraft.simulation.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.electrical.CreativeGeneratorElement;
import com.ostapyrih.voltcraft.simulation.generation.SunBudget;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Batteries in series that start with unlike charges. */
class BatteryStringTest {

    private static double[][] charge(BatteryChemistry chemistry, int cells, double... charges) {
        double full = 3.0 * cells * chemistry.getFullChargeVoltage();
        CreativeGeneratorElement supply = new CreativeGeneratorElement(() -> true, () -> full, () -> 0.05, () -> 20.0, new double[2]);
        BatteryElement[] packs = new BatteryElement[3];
        for (int i = 0; i < 3; i++) {
            packs[i] = new BatteryElement(chemistry, cells, 1, () -> false, new double[2]);
        }
        ElectricalKernel kernel = new ElectricalKernel();
        kernel.setNodeCount(4);
        kernel.setOmega(0.0);
        // Terminals are minus, plus.
        kernel.setElements(List.of(supply, packs[0], packs[1], packs[2]),
            List.of(new int[]{0, 3}, new int[]{0, 1}, new int[]{1, 2}, new int[]{2, 3}));
        for (int i = 0; i < 3; i++) {
            kernel.setElementState(i + 1, new double[]{charges[i], 25.0, 1.0});
        }
        for (int tick = 0; tick < 8000; tick++) {
            ElectricalKernel.KernelSolveResult result = kernel.tick();
            assertTrue(result.converged(), chemistry + " tick " + tick + ", residual " + result.residual());
        }
        return new double[][]{kernel.getElementState(1), kernel.getElementState(2), kernel.getElementState(3)};
    }

    @Test
    void threeUnevenPacksAllFill() {
        for (double[] pack : charge(BatteryChemistry.LEAD_ACID, 6, 1.0, 0.97, 0.985)) {
            assertEquals(1.0, pack[BatteryElement.STATE_SOC], 0.005);
            assertTrue(pack[BatteryElement.STATE_TEMP] < 50.0, "temperature " + pack[BatteryElement.STATE_TEMP]);
        }
        for (double[] pack : charge(BatteryChemistry.LIFEPO4, 15, 0.97, 1.0, 0.985)) {
            assertEquals(1.0, pack[BatteryElement.STATE_SOC], 0.005);
            assertTrue(pack[BatteryElement.STATE_TEMP] < 50.0, "temperature " + pack[BatteryElement.STATE_TEMP]);
        }
    }

    /** A row of batteries side by side, fed at one end: the near one gets more at first, then they even out. */
    @Test
    void threeUnevenPacksSideBySideEvenOut() {
        for (BatteryChemistry chemistry : List.of(BatteryChemistry.LIFEPO4, BatteryChemistry.LEAD_ACID)) {
            int cells = chemistry == BatteryChemistry.LIFEPO4 ? 15 : 6;
            double full = cells * chemistry.getFullChargeVoltage();
            ElectricalKernel kernel = new ElectricalKernel();
            kernel.setNodeCount(4);
            kernel.setOmega(0.0);
            kernel.setElements(List.of(
                    new CreativeGeneratorElement(() -> true, () -> full, () -> 0.005, () -> 20.0, new double[2]),
                    new BatteryElement(chemistry, cells, 1, () -> false, new double[2]),
                    new BatteryElement(chemistry, cells, 1, () -> false, new double[2]),
                    new BatteryElement(chemistry, cells, 1, () -> false, new double[2]),
                    new AdapterTopologyTest.ResistorElement(0.005), new AdapterTopologyTest.ResistorElement(0.005)),
                List.of(new int[]{0, 1}, new int[]{0, 1}, new int[]{0, 2}, new int[]{0, 3}, new int[]{1, 2}, new int[]{2, 3}));
            double[] charges = {0.7, 0.5, 0.3};
            for (int i = 0; i < 3; i++) {
                kernel.setElementState(i + 1, new double[]{charges[i], 25.0, 1.0});
            }
            for (int tick = 1; tick <= 40000; tick++) {
                assertTrue(kernel.tick().converged(), chemistry + " tick " + tick);
                if (tick == 12000) {
                    assertEquals(kernel.getElementState(1)[BatteryElement.STATE_SOC], kernel.getElementState(3)[BatteryElement.STATE_SOC], 0.1, chemistry + " evens out");
                }
            }
            for (int i = 1; i <= 3; i++) {
                assertEquals(1.0, kernel.getElementState(i)[BatteryElement.STATE_SOC], 0.005, chemistry + " pack " + i);
            }
        }
    }

    @Test
    void sunBudgetBacksOffAndComesBack() {
        SunBudget budget = new SunBudget();
        assertEquals(98.5, budget.usable(100.0, 0.0), 1e-9);
        assertEquals(88.0, budget.usable(100.0, 10.0), 1e-9);
        budget.watch(true, 100.0);
        budget.watch(false, 100.0);
        assertEquals(0.9, budget.share(), 1e-9);
        for (int tick = 0; tick < 500; tick++) {
            budget.watch(true, 100.0);
        }
        assertEquals(0.9, budget.share(), 1e-9);
        for (int tick = 0; tick < 400; tick++) {
            budget.watch(true, 100.0);
        }
        assertEquals(1.0, budget.share(), 1e-9);
        // The evening is no collapse.
        budget.watch(false, 2.0);
        assertEquals(1.0, budget.share(), 1e-9);
    }
}
