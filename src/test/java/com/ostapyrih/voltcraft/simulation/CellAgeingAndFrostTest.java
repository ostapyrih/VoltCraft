package com.ostapyrih.voltcraft.simulation;

import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import com.ostapyrih.voltcraft.simulation.chemistry.CellCharger;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CellAgeingAndFrostTest {
    @Test
    void aMonthOnTheShelfEmptiesNimhButNotAlkaline() {
        assertEquals(0.70, BatteryChemistry.NIMH.keptAfterDays(30.0), 1e-9);
        assertTrue(BatteryChemistry.ALKALINE.keptAfterDays(30.0) > 0.99);
        assertTrue(BatteryChemistry.LITHIUM_THIONYL.keptAfterDays(3650.0) > 0.88, "ten years cost a thionyl cell a tenth");
    }

    /** What happens in steps equals what happens at once. */
    @ParameterizedTest
    @EnumSource(BatteryChemistry.class)
    void lossDoesNotDependOnHowOftenItIsBooked(BatteryChemistry cell) {
        double steps = 1.0;
        for (int day = 0; day < 30; day++) {
            steps *= cell.keptAfterDays(1.0);
        }
        assertEquals(cell.keptAfterDays(30.0), steps, 1e-9);
    }

    @Test
    void lithiumIronPhosphateRefusesChargeInFrostAndTitanateDoesNot() {
        assertFalse(BatteryElement.acceptsCharge(BatteryChemistry.LIFEPO4, 0.5, -5.0));
        assertTrue(BatteryElement.acceptsCharge(BatteryChemistry.LIFEPO4, 0.5, 1.0));
        assertTrue(BatteryElement.acceptsCharge(BatteryChemistry.LTO, 0.5, -25.0));
        assertEquals(0.0, CellCharger.wantedAmps(BatteryChemistry.LI_ION_18650, new CellCharger.Cell(0.5, 1.0, -5.0)));
        assertTrue(CellCharger.wantedAmps(BatteryChemistry.NICD, new CellCharger.Cell(0.5, 1.0, -5.0)) > 0.0);
    }

    @Test
    void thionylWorksWhereAlkalineIsFrozen() {
        assertTrue(BatteryChemistry.ALKALINE.isFrozenAt(-25.0));
        assertFalse(BatteryChemistry.LITHIUM_THIONYL.isFrozenAt(-25.0));
        double ohms = BatterySimulation.getInternalResistance(BatteryChemistry.LITHIUM_THIONYL, 0.9, -25.0, 1.0);
        assertTrue(3.6 - 0.01 * ohms > 3.3, "10 mA for a sensor");
    }

    /** A clock takes 15 uA: 36 of 220 mAh in 100 days. A tool taking 1 W finds no such cell. */
    @Test
    void coinCellFeedsAClockButNotATool() {
        BatteryChemistry coin = BatteryChemistry.COIN_CR2032;
        double used = 15e-6 * 24.0 * 100.0 / coin.getCapacityAmpHours();
        assertEquals(1.0 / 6.0, used, 0.01);
        double ohms = BatterySimulation.getInternalResistance(coin, 0.8, 20.0, 1.0);
        assertTrue(Math.pow(coin.restVoltageAt(0.8), 2) / (4.0 * ohms) < 0.3, "most it can give, W");
    }
}
