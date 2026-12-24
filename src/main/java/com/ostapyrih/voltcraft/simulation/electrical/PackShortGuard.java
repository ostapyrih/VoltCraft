package com.ostapyrih.voltcraft.simulation.electrical;

import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;

/** Short-circuit cut-out of a lithium pack: opens at once and tries again after ten seconds. */
public final class PackShortGuard {
    /** Above the rated current, so that inverters may start. */
    private static final double TRIP_MULTIPLE = 3.0;
    private static final int PAUSE_TICKS = 200;

    private int ticks;
    private int pause;

    /** @return whether the pack is cut off */
    public boolean update(BatteryChemistry chemistry, int parallel, double amps) {
        if (pause > 0) {
            pause--;
        } else if (chemistry.cutsShortCircuit() && amps > TRIP_MULTIPLE * BatteryElement.maxDischargeAmps(chemistry, parallel)) {
            if (++ticks >= ShortCircuit.CONFIRM_TICKS) {
                ticks = 0;
                pause = PAUSE_TICKS;
            }
        } else {
            ticks = 0;
        }
        return isOpen();
    }

    public boolean isOpen() {
        return pause > 0;
    }
}
