package com.ostapyrih.voltcraft.simulation.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.electrical.CrankElement;
import com.ostapyrih.voltcraft.simulation.electrical.RackElement;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Where charge may go and what it costs: full packs, primary cells, losses, AC, hot cables. */
class StoragePhysicsTest {

    /** Two-terminal source: EMF behind a resistance, positive at terminals[1]. */
    private record Source(double emf, double ohms) implements ElectricalElement {
        @Override public int terminalCount() { return 2; }
        @Override public int stateCount() { return 0; }
        @Override public void stamp(Complex[][] y, Complex[] in, int[] t, Complex[] v, double[] s, double omega) {
            Stamps.thevenin(y, in, t[1], t[0], new Complex(1.0 / ohms, 0.0), new Complex(emf, 0.0));
        }
        @Override public void derivatives(double[] dx, double[] s, Complex[] vt, Complex[] it) { }
    }

    private static ElectricalKernel kernel(double omega, double[] state, ElectricalElement... elements) {
        ElectricalKernel k = new ElectricalKernel();
        k.setNodeCount(2);
        k.setOmega(omega);
        k.setElements(List.of(elements), java.util.Collections.nCopies(elements.length, new int[]{0, 1}));
        k.setConductors(List.of());
        k.setElementState(0, state);
        return k;
    }

    private static BatteryElement pack(BatteryChemistry chemistry) {
        return new BatteryElement(chemistry, 4, 1, () -> false, new double[2]);
    }

    /** Amps into the pack after {@code ticks} converged ticks. */
    private static double chargeAmps(ElectricalKernel k, int ticks) {
        for (int i = 0; i < ticks; i++) {
            assertTrue(k.tick().converged(), "tick " + i + " must converge");
        }
        k.solve();
        return -k.terminalCurrents(0)[0].re;
    }

    @ParameterizedTest
    @EnumSource(BatteryChemistry.class)
    void fullPackLetsOnlyABalancingCurrentPastAndStillDelivers(BatteryChemistry chemistry) {
        double full = BatteryElement.packFullVoltage(chemistry, 4);
        double[] state = {1.0, 20.0, 1.0};
        double most = chemistry.isRechargeable() ? BatteryElement.BALANCE_C_RATE * chemistry.getCapacityAmpHours() : 0.0;
        assertEquals(most, chargeAmps(kernel(0.0, state, pack(chemistry), new Source(full * 1.2, 0.05)), 20), 0.05);
        assertEquals(0.0, chargeAmps(kernel(0.0, state, pack(chemistry), new Source(full, 0.05)), 20), 1e-3);
        assertTrue(chargeAmps(kernel(0.0, state, pack(chemistry), new Source(0.0, 100.0)), 1) < -0.01,
            "a full pack must still feed a load");
    }

    @ParameterizedTest
    @EnumSource(BatteryChemistry.class)
    void onlyRechargeableCellsTakeCharge(BatteryChemistry chemistry) {
        double[] state = {0.5, 20.0, 1.0};
        double source = BatteryElement.packEmf(chemistry, 4, 0.5) + 1.0;
        double block = chargeAmps(kernel(0.0, state, pack(chemistry), new Source(source, 0.5)), 5);
        RackElement rack = new RackElement(() -> 4, () -> true, () -> false, () -> chemistry, new double[2]);
        double racked = chargeAmps(kernel(0.0, state, rack, new Source(source, 0.5)), 5);
        if (chemistry.isRechargeable()) {
            assertTrue(block > 0.1 && racked > 0.1, "must charge: " + block + " / " + racked);
        } else {
            assertEquals(0.0, block, 1e-3);
            assertEquals(0.0, racked, 1e-3);
        }
    }

    @Test
    void chargingLosesEnergyAndAWornPackHoldsLess() {
        BatteryElement pack = pack(BatteryChemistry.LEAD_ACID);
        double[] in = new double[3];
        double[] out = new double[3];
        double[] worn = new double[3];
        Complex[] v = {Complex.ZERO, new Complex(8.0, 0.0)};
        pack.derivatives(in, new double[]{0.5, 20.0, 1.0}, v,
            new Complex[]{new Complex(-10.0, 0.0), new Complex(10.0, 0.0)});
        pack.derivatives(out, new double[]{0.5, 20.0, 1.0}, v,
            new Complex[]{new Complex(10.0, 0.0), new Complex(-10.0, 0.0)});
        pack.derivatives(worn, new double[]{0.5, 20.0, 0.5}, v,
            new Complex[]{new Complex(10.0, 0.0), new Complex(-10.0, 0.0)});
        assertEquals(0.85, in[0] / -out[0], 1e-9);
        assertEquals(2.0, worn[0] / out[0], 1e-9);
        assertTrue(out[2] < 0.0, "cycling must wear the pack");
    }

    /** 100 Ah at 100 A lasts an hour of use: 150 seconds of play. */
    @Test
    void storageRunsOnGameTime() {
        double[] dx = new double[3];
        pack(BatteryChemistry.LIFEPO4).derivatives(dx, new double[]{0.5, 20.0, 1.0},
            new Complex[]{Complex.ZERO, new Complex(13.0, 0.0)},
            new Complex[]{new Complex(100.0, 0.0), new Complex(-100.0, 0.0)});
        assertEquals(-1.0 / 150.0, dx[0], 1e-9);
    }

    @ParameterizedTest
    @EnumSource(BatteryChemistry.class)
    void packIdlesBetweenRestAndChargeVoltage(BatteryChemistry chemistry) {
        double rest = BatteryElement.packEmf(chemistry, 4, 1.0);
        double hold = BatteryElement.packFloatVoltage(chemistry, 4);
        assertTrue(hold >= rest && hold <= BatteryElement.packFullVoltage(chemistry, 4));
        assertEquals(0.0, chargeAmps(kernel(0.0, new double[]{1.0, 20.0, 1.0}, pack(chemistry),
            new Source(hold, 0.05)), 5), 1e-3);
    }

    /** At the charger's constant voltage the current fades out as the pack fills. */
    @ParameterizedTest
    @EnumSource(value = BatteryChemistry.class, names = {"LIFEPO4", "LEAD_ACID", "LTO", "NIMH", "NICD", "LI_ION_18650"})
    void constantVoltageChargeTapers(BatteryChemistry chemistry) {
        Source charger = new Source(BatteryElement.packFullVoltage(chemistry, 4), 0.05);
        double last = Double.POSITIVE_INFINITY;
        for (double soc : new double[]{0.5, 0.9, 0.97, 0.99, 0.999, 1.0}) {
            double amps = chargeAmps(kernel(0.0, new double[]{soc, 20.0, 1.0}, pack(chemistry), charger), 0);
            assertTrue(amps < last && amps > -1e-3, soc + ": " + amps + " after " + last);
            last = amps;
        }
        assertEquals(0.0, last, 1e-3);
    }

    @Test
    void emptyPackGivesNothing() {
        assertEquals(0.0, chargeAmps(kernel(0.0, new double[]{0.0, 20.0, 1.0},
            pack(BatteryChemistry.LEAD_ACID), new Source(0.0, 10.0)), 3), 1e-3);
    }

    @Test
    void alternatingCurrentHeatsButDoesNotCharge() {
        double[] state = {0.5, 20.0, 1.0};
        ElectricalKernel k = kernel(GridConstants.AC_OMEGA_RAD_PER_S, state,
            pack(BatteryChemistry.LI_ION_18650), new Source(230.0, 20.0));
        for (int i = 0; i < 100; i++) {
            assertTrue(k.tick().converged());
        }
        assertEquals(0.5, k.getElementState(0)[0], 1e-12);
        assertTrue(k.getElementState(0)[1] > 20.1, "T=" + k.getElementState(0)[1]);
    }

    @Test
    void crankIsNotDrivenByTheBattery() {
        double amps = -chargeAmps(kernel(0.0, new double[]{0.2, 0.0},
            new CrankElement(new double[2]), new Source(12.0, 0.01)), 1);
        assertEquals(0.0, amps, 1e-3);
    }

    @Test
    void hotCableResistsMoreAndLosesItsInsulation() {
        ConductorType copper = ConductorType.INSULATED_COPPER;
        CableConductorAdapter cable = CableConductorAdapter.cableLink(0, 1, copper.getBaseResistance(), copper,
            BlockPos.ZERO, BlockPos.ZERO.east(), BlockPos.ZERO, 1.0, GridConstants.AMBIENT_C);
        assertEquals(0.0068, cable.resistance(), 1e-12);
        cable.setTemperature(120.0);
        assertEquals(0.0068 * 1.393, cable.resistance(), 1e-9);
        assertEquals(120.0, cable.meltingTemp(), 0.0);
        assertTrue(meltsAt(copper, 60.0), "60 A burns 32 A insulation");
    }

    @ParameterizedTest
    @EnumSource(ConductorType.class)
    void everyCableCarriesItsRatedCurrent(ConductorType type) {
        assertTrue(!meltsAt(type, type.getMaxAmpacity()), type + " must survive its rating");
    }

    private static boolean meltsAt(ConductorType type, double amps) {
        CableConductorAdapter cable = CableConductorAdapter.cableLink(0, 1, type.getBaseResistance(), type,
            BlockPos.ZERO, BlockPos.ZERO.east(), BlockPos.ZERO, 1.0, GridConstants.AMBIENT_C);
        ElectricalKernel k = new ElectricalKernel();
        k.setNodeCount(2);
        k.setOmega(0.0);
        k.setElements(List.of(new Source(amps * 1000.0, 1000.0)), List.of(new int[]{0, 1}));
        k.setConductors(List.of(cable));
        for (int i = 0; i < 20000 && k.findMeltedConductors().isEmpty(); i++) {
            k.tick();
        }
        return !k.findMeltedConductors().isEmpty();
    }
}
