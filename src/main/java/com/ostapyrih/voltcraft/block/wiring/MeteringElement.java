package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.Stamps;

/** Lets the live through and touches the neutral; terminals: before, behind, neutral, neutral. */
final class MeteringElement implements ElectricalElement {
    private static final double CONTACT_OHMS = 0.001;
    private double wattHours;
    private double volts;
    private double amps;
    private double watts;
    /** Whether the circuit was calculated since the last count; without wires nothing is. */
    private boolean measured;

    double wattHours() {
        return wattHours;
    }

    void setWattHours(double wattHours) {
        this.wattHours = wattHours;
    }

    double volts() {
        return volts;
    }

    double amps() {
        return amps;
    }

    /** Active power, negative while it flows back. */
    double watts() {
        return watts;
    }

    /** Once per tick. Energy fed back is not counted. */
    void count() {
        if (!measured) {
            volts = 0.0;
            amps = 0.0;
            watts = 0.0;
        }
        measured = false;
        if (watts > 0.0 && Double.isFinite(watts)) {
            wattHours += VoltcraftApi.wattHoursPerTick(watts);
        }
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        Stamps.admittance(y, terminals[0], terminals[1], new Complex(1.0 / CONTACT_OHMS, 0.0));
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        Complex across = vt[1].sub(vt[2]);
        Complex drop = vt[0].sub(vt[1]);
        volts = across.magnitude();
        amps = drop.magnitude() / CONTACT_OHMS;
        watts = (across.re * drop.re + across.im * drop.im) / CONTACT_OHMS;
        measured = true;
    }
}
