package com.ostapyrih.voltcraft.conversion;

import com.ostapyrih.voltcraft.simulation.core.ElectricalState;
import com.ostapyrih.voltcraft.simulation.conversion.EuConverterLogic;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class EuConverterTest {

    /** Input that makes this many FE a tick: 100 W each, 5 % lost, 5 W for the bridge itself. */
    private static double wattsFor(double fePerTick) {
        return fePerTick * 100.0 / 0.95 + 5.0;
    }

    @Test
    void testSmallConversionProducesOneEuTick() {
        EuConverterLogic converter = new EuConverterLogic(new BlockPos(0, 64, 0));
        assertFalse(converter.isTripped());
        assertEquals(0, converter.getStoredEu());

        // Supply 230V AC for 1 tick (0.05s)
        double voltage = 230.0;
        double current = (wattsFor(1.0) + 1e-6) / voltage;
        converter.onPowerReceived(voltage, current, 0.05, 50.0);

        assertEquals(ElectricalState.NOMINAL, converter.getElectricalState());
        assertEquals(1, converter.getStoredEu(), "100 W of output should yield exactly 1 EU/t");
        assertEquals(1, converter.getTotalEuGenerated());
    }

    @Test
    void testHighPowerConversionProduces32EuTick() {
        EuConverterLogic converter = new EuConverterLogic();

        // 3373 W @ 230V AC -> 3200 W of output, 32 EU/t
        double voltage = 230.0;
        double current = (wattsFor(32.0) + 1e-6) / voltage;
        converter.onPowerReceived(voltage, current, 0.05, 50.0);

        assertEquals(ElectricalState.NOMINAL, converter.getElectricalState());
        assertEquals(32, converter.getStoredEu(), "3373 W should yield 32 EU/t");
        assertEquals(32, converter.getTotalEuGenerated());
    }

    @Test
    void testDcWaveformRejectionProducesZeroEu() {
        EuConverterLogic converter = new EuConverterLogic();

        // Supply 230V DC (0.0 Hz) @ 1000W
        converter.onPowerReceived(230.0, 4.35, 0.05, 0.0);

        assertEquals(ElectricalState.OFF, converter.getElectricalState(), "DC input must be rejected");
        assertEquals(0, converter.getStoredEu(), "No EU should be produced from DC");
        assertFalse(converter.isAcOperatingValid());
    }

    @Test
    void testBrownoutVoltageBelow207VProducesZeroEu() {
        EuConverterLogic converter = new EuConverterLogic();

        // Supply 120V AC (below 207V) @ 50Hz
        converter.onPowerReceived(120.0, 2.0, 0.05, 50.0);

        assertEquals(ElectricalState.BROWNOUT, converter.getElectricalState(), "120V AC should report brownout");
        assertEquals(0, converter.getStoredEu(), "No EU should be produced during brownout");
        assertFalse(converter.isAcOperatingValid());
    }

    @Test
    void testOvervoltageSurgeTrip() {
        EuConverterLogic converter = new EuConverterLogic();

        // Supply 260V AC (> 253V max operating)
        converter.onPowerReceived(260.0, 1.0, 0.05, 50.0);

        assertTrue(converter.isTripped(), "Converter must trip on overvoltage surge");
        assertEquals(ElectricalState.SURGE, converter.getElectricalState());
        assertEquals(0, converter.getStoredEu());

        // Subsequent valid power should still be blocked while tripped
        converter.onPowerReceived(230.0, 0.435, 0.05, 50.0);
        assertEquals(0, converter.getStoredEu(), "Blocked while tripped");

        // Reset trip
        converter.resetTrip();
        assertFalse(converter.isTripped());

        // Now power should be accepted
        converter.onPowerReceived(230.0, (wattsFor(1.0) + 1e-6) / 230.0, 0.05, 50.0);
        assertEquals(1, converter.getStoredEu(), "Power accepted after reset");
    }

    @Test
    void testFractionalPowerAccumulation() {
        EuConverterLogic converter = new EuConverterLogic();

        // Half an EU of power for 1 tick (stored: 0, accumulator: 0.5)
        converter.onPowerReceived(230.0, (wattsFor(0.5) + 1e-6) / 230.0, 0.05, 50.0);
        assertEquals(0, converter.getStoredEu());

        // The other half (stored: 1, accumulator: 0.0)
        converter.onPowerReceived(230.0, (wattsFor(0.5) + 1e-6) / 230.0, 0.05, 50.0);
        assertEquals(1, converter.getStoredEu());
    }

    @Test
    void testPowerDemandCalculation() {
        EuConverterLogic converter = new EuConverterLogic();
        converter.onPowerReceived(230.0, 0.0, 0.05, 50.0);

        // Buffer empty (10,000 EU deficit), downstream load 0 -> demand caps buffer replenishment at 8 EU/t
        // Demand = 8 EU/t * 100 W/EU / 0.95 + 5 W idle = 847 W
        converter.updatePowerDemand(0.0);
        assertEquals(wattsFor(8.0), converter.getTargetDemandWatts(), 1e-4);

        // When downstream consumes 10 EU/t
        converter.updatePowerDemand(10.0);
        // Demand for 10 + 8 EU/t
        assertEquals(wattsFor(18.0), converter.getTargetDemandWatts(), 1e-4);

        // When buffer is full and downstream load is 5 EU/t
        converter.setStoredEu(converter.getCapacity());
        converter.updatePowerDemand(5.0);
        // Buffer deficit is 0, so neededEu = 5.0
        assertEquals(wattsFor(5.0), converter.getTargetDemandWatts(), 1e-4);
    }

    @Test
    void testEnergyExtraction() {
        EuConverterLogic converter = new EuConverterLogic();
        converter.setStoredEu(1000);

        long extracted = converter.extractEu(128);
        assertEquals(128, extracted);
        assertEquals(872, converter.getStoredEu());

        // Clamped by MAX_EXTRACT_RATE (128)
        extracted = converter.extractEu(1000);
        assertEquals(128, extracted);
        assertEquals(744, converter.getStoredEu());
    }

    @Test
    void testThermalDissipationAndCooling() {
        EuConverterLogic converter = new EuConverterLogic();
        converter.setTemperatureCelsius(80.0);

        // Cooling when idle (input power = 0)
        converter.updateThermal(1.0); // 1 second
        assertTrue(converter.getTemperatureCelsius() < 80.0, "Should passively cool towards 20°C");
    }

    /** What does not come out as FE stays as heat, whether a machine takes the FE or not. */
    @Test
    void testFivePercentBecomesHeat() {
        EuConverterLogic converter = new EuConverterLogic();
        converter.onPowerReceived(230.0, 1005.0 / 230.0, 0.05, 50.0);
        assertEquals(55.0, converter.getLossWatts(), 1e-6);
        assertEquals(9, converter.getStoredEu());
        for (int tick = 0; tick < 20 * 60 * 10; tick++) {
            converter.setStoredEu(0);
            converter.onPowerReceived(230.0, wattsFor(32.0) / 230.0, 0.05, 50.0);
            converter.updateThermal(0.05);
        }
        assertFalse(converter.isTripped(), "Full power for ten minutes at " + converter.getTemperatureCelsius());
    }
}
