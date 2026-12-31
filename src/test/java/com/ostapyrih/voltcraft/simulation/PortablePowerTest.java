package com.ostapyrih.voltcraft.simulation;

import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.CellPack;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.generation.SunInput;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortablePowerTest {
    private static final double SECONDS = 0.5;

    /** Joules of clock time that go in from empty to full, and out again. */
    private static double fill(CellPack pack, double watts) {
        double joules = 0.0;
        for (int i = 0; i < 200_000 && pack.wantedWatts(watts) > 0.0; i++) {
            double offered = pack.wantedWatts(watts) * SECONDS;
            joules += offered - pack.charge(offered, SECONDS, watts, 20.0);
        }
        return joules;
    }

    private static double empty(CellPack pack, double watts) {
        double joules = 0.0;
        for (int i = 0; i < 200_000 && pack.charge() > 0.0; i++) {
            joules += watts * SECONDS - pack.discharge(watts * SECONDS, SECONDS, 20.0);
        }
        return joules;
    }

    @Test
    void packGivesItsRatingAndNoMoreThanItGot() {
        for (BatteryChemistry chemistry : new BatteryChemistry[]{BatteryChemistry.LIFEPO4, BatteryChemistry.LI_ION_18650}) {
            CellPack pack = new CellPack(chemistry, 1000.0);
            pack.set(0.0, 1.0, 20.0);
            double in = fill(pack, 400.0) * GridConstants.STORAGE_TIME_SCALE / 3600.0;
            assertEquals(1.0, pack.charge(), 1.0e-6, chemistry + " full");
            double out = empty(pack, 400.0) * GridConstants.STORAGE_TIME_SCALE / 3600.0;
            assertTrue(out < in, chemistry + ": " + in + " Wh in, " + out + " out");
            assertEquals(1000.0, out, 80.0, chemistry + " Wh out");
            assertTrue(out / in > 0.88, chemistry + " round trip " + out / in);
        }
    }

    @Test
    void frozenPackDoesNotCharge() {
        CellPack pack = new CellPack(BatteryChemistry.LIFEPO4, 256.0);
        pack.set(0.5, 1.0, -10.0);
        assertTrue(pack.isTooColdToCharge());
        assertEquals(0.0, pack.wantedWatts(100.0));
        assertEquals(50.0, pack.charge(50.0, SECONDS, 100.0, -10.0), 1.0e-9);
    }

    /** A source of {@code open} volts behind {@code ohms}, with at most {@code most} amps. */
    private static double[] settle(SunInput input, double open, double ohms, double most, double room) {
        double volts = open;
        double amps = 0.0;
        for (int i = 0; i < 400; i++) {
            double g = input.next(volts, amps, room);
            amps = Math.min(most, open * g / (1.0 + ohms * g));
            volts = g > 0.0 ? amps / g : open;
        }
        return new double[]{volts, amps};
    }

    @Test
    void sunInputKeepsItsLimits() {
        double[] panel = settle(new SunInput(11.0, 60.0, 15.0, 500.0), 21.0, 0.5, 5.5, 500.0);
        assertEquals(5.5 * (21.0 - 5.5 * 0.5), panel[0] * panel[1], 8.0, "best point of a panel");
        double[] battery = settle(new SunInput(11.0, 60.0, 15.0, 500.0), 13.0, 0.01, 500.0, 500.0);
        assertEquals(15.0, battery[1], 1.0, "amps from a car battery");
        double[] full = settle(new SunInput(11.0, 60.0, 15.0, 500.0), 40.0, 0.1, 500.0, 60.0);
        assertEquals(60.0, full[0] * full[1], 6.0, "only what there is room for");
        assertEquals(0.0, settle(new SunInput(11.0, 30.0, 8.0, 110.0), 48.0, 0.1, 50.0, 100.0)[1], 1.0e-9, "too many volts");
        assertEquals(0.0, settle(new SunInput(11.0, 30.0, 8.0, 110.0), -13.0, 0.1, 50.0, 100.0)[1], 1.0e-9, "swapped poles");
    }
}
