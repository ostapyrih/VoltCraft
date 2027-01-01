package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.api.device.InputSpec;
import com.ostapyrih.voltcraft.api.device.CurrentType;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlugTypeTest {
    /** Steady temperature: I²·R(T) = k·(T − 20). */
    private static double celsius(ConductorType cord, double amps) {
        double heat = amps * amps * cord.getBaseResistance();
        double left = cord.getCoolingRate() - heat * cord.getTempCoefficient();
        return left <= 0.0 ? Double.POSITIVE_INFINITY : 20.0 + heat / left;
    }

    @ParameterizedTest
    @EnumSource(PlugType.class)
    void cordHoldsItsRatingAndBurnsAboveIt(PlugType plug) {
        ConductorType cord = ConductorType.cordOf(plug);
        assertTrue(celsius(cord, plug.maxAmps()) < 0.95 * cord.getMaxInsulationTemp(), "rated current");
        assertTrue(celsius(cord, 1.35 * cord.getMaxAmpacity()) > cord.getMaxInsulationTemp(), "overload");
    }

    @Test
    void typeDecidesTheLines() {
        InputSpec plain = InputSpec.constantPower(230.0, () -> 100.0);
        assertEquals(PlugType.SCHUKO, plain.plug().plugType());
        assertEquals(0, plain.plug(PlugType.EURO).moreLines().size());
        assertEquals(2, plain.plug(PlugType.CEE_32).moreLines().size());
        assertThrows(IllegalArgumentException.class, () -> plain.plug(PlugType.CEE_16).dc());
        assertTrue(PlugType.EURO.fits(PlugType.SCHUKO));
        assertFalse(PlugType.CEE_16.fits(PlugType.CEE_32));
        assertEquals(CurrentType.DC, plain.plug(PlugType.USB).current());
        assertFalse(PlugType.USB.fits(PlugType.SCHUKO));
        assertThrows(IllegalArgumentException.class, () -> plain.plug(PlugType.EURO, PlugType.USB));
    }

    @Test
    void lowVoltagePlugsKeepApart() {
        assertFalse(PlugType.DC.fits(PlugType.USB));
        assertFalse(PlugType.USB_C.fits(PlugType.DC));
        assertEquals(CurrentType.DC, InputSpec.constantPower(18.0, () -> 30.0).plug(PlugType.DC).current());
        assertFalse(PlugType.USB.fits(PlugType.USB_C));
        assertEquals(CurrentType.DC, InputSpec.constantPower(20.0, () -> 60.0).plug(PlugType.USB_C, PlugType.USB).current());
        assertThrows(IllegalArgumentException.class, () -> InputSpec.constantPower(12.0, () -> 5.0).plug(PlugType.USB_C));
    }
}
