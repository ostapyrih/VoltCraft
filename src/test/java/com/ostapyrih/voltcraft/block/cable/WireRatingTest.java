package com.ostapyrih.voltcraft.block.cable;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** What the tooltip promises: a wire lasts at its rated current and burns through a fifth or so above it. */
class WireRatingTest {
    @ParameterizedTest
    @EnumSource(names = {"INSULATED_COPPER", "HEAVY_COPPER", "COPPER_50"})
    void lastsAtItsRatingAndBurnsAbove(ConductorType wire) {
        assertTrue(settles(wire, wire.getMaxAmpacity()) < wire.getMaxInsulationTemp() - 15.0, "rated current");
        assertTrue(settles(wire, 1.25 * wire.getMaxAmpacity()) > wire.getMaxInsulationTemp(), "a quarter too much");
    }

    /** Temperature one block of wire reaches in air of 20 °C. */
    private static double settles(ConductorType wire, double amps) {
        double t = 20.0;
        for (int i = 0; i < 1000; i++) {
            double ohms = wire.getBaseResistance() * (1.0 + wire.getTempCoefficient() * (t - 20.0));
            t = 20.0 + amps * amps * ohms / wire.getCoolingRate();
        }
        return t;
    }
}
