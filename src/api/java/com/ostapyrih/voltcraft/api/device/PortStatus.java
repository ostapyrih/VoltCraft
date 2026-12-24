package com.ostapyrih.voltcraft.api.device;

/** State of one terminal pair after the last tick. */
public enum PortStatus {
    /** No voltage, or an output that is switched off. */
    NO_POWER,
    /** Working within its rating. */
    NOMINAL,
    /** Below the lowest permitted voltage. Electronics draw nothing and try again after a second. */
    BROWNOUT,
    /** Above the highest permitted voltage, but not yet dangerous. */
    OVERVOLTAGE,
    /** More than 1.3 times the highest permitted voltage. Electronics disconnect until {@link ElectricalPort#reset()}. */
    SURGE,
    /** AC where DC is needed, or the other way round. */
    WRONG_CURRENT,
    /** Plus and minus of a DC input are swapped. */
    REVERSED,
    /** An output asked for more than it can give; its voltage sags. */
    OVERLOAD,
    /** An output disconnected by a source of another frequency until {@link ElectricalPort#reset()}. */
    TRIPPED;

    /** Whether the device can do its work: it has voltage, and not too little. */
    public boolean isPowered() {
        return this == NOMINAL || this == OVERVOLTAGE || this == OVERLOAD;
    }
}
