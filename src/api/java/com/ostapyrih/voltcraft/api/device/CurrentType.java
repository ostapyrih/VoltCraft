package com.ostapyrih.voltcraft.api.device;

/** What a device can run on. */
public enum CurrentType {
    DC, AC,
    /** Both, as a heater or a universal power supply. */
    ANY;

    public boolean accepts(double frequencyHz) {
        return this == ANY || (this == AC) == (frequencyHz > 0.0);
    }
}
