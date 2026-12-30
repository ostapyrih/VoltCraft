package com.ostapyrih.voltcraft.api.grid;

/** Position of a switch or a protection. Since 1.6. */
public enum SwitchState {
    CLOSED,
    /** Switched off, or a fuse box without a cartridge. */
    OPEN,
    /** Opened by itself: a breaker that waits for a reset, or a blown fuse. */
    TRIPPED
}
