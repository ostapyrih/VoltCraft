package com.ostapyrih.voltcraft.block.wiring;

/** Something on the wall that counts the energy which goes through it. */
public interface Metering {
    double wattHours();

    double watts();

    double volts();

    double amps();
}
