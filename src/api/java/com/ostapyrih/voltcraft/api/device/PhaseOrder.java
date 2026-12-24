package com.ostapyrih.voltcraft.api.device;

/** Order in which the three lines of a port reach their peaks. Since 1.1. */
public enum PhaseOrder {
    /** Not a three-phase supply, or a line is missing. */
    NONE,
    /** L1, L2, L3: a motor turns forwards. */
    FORWARD,
    /** Two lines are swapped: a motor turns backwards. */
    REVERSE
}
