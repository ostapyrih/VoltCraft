package com.ostapyrih.voltcraft.api.electrical;

/** Why a device or a wire carries no useful power; the most telling reason wins. */
public enum DeviceFault {
    NONE,
    /** Its protection opened and waits for a reset. */
    TRIPPED,
    /** Switched off, out of fuel, or without sun. */
    NOT_RUNNING,
    /** A battery with no charge or no cells. */
    EMPTY,
    /** No closed loop: a wire is missing or a switch is open. */
    NO_RETURN_PATH,
    /** The loop is whole but for a device whose protection opened. */
    PROTECTION_OPEN,
    /** A closed loop without a working source. */
    NO_VOLTAGE,
    /** AC where DC is needed, or the other way round. */
    WRONG_CURRENT,
    /** Plus and minus are swapped. */
    REVERSED,
    UNDERVOLTAGE,
    OVERVOLTAGE,
    /** A battery too cold to charge, or frozen. Since 1.1. */
    TOO_COLD,
    /** A grid-tie inverter without another AC source on its line. Since 1.1. */
    NO_GRID,
    /** Its output terminals are joined by next to no resistance. Since 1.1. */
    SHORT_CIRCUIT
}
