package com.ostapyrih.voltcraft.api.device;

/** Plugs of the European mains and of low voltage, each with a cord of matching thickness that the player crafts. Since 1.3. */
public enum PlugType {
    /** Flat plug with two pins and a thin cord, for double-insulated devices up to 2.5 A: chargers, lamps, radios. */
    EURO(2.5, 1, false),
    /** The common 230 V plug with earth contacts: computers, kettles, heaters. */
    SCHUKO(16.0, 1, true),
    /** Red plug with five pins: 230/400 V, 11 kW. */
    CEE_16(16.0, 3, true),
    /** The bigger red plug: 22 kW. It does not fit the socket for 16 A. */
    CEE_32(32.0, 3, true),
    /** 5 V DC from a USB adapter, 2 A at most from a simple one. The device gets about 4.6 V at full load. Since 1.7. */
    USB(3.0, 1, false),
    /** USB with a choice of voltage: the charger gives what the device is made for, 5, 9, 15 or 20 V. Since 1.7. */
    USB_C(5.0, 1, false),
    /**
     * The round DC plug of power adapters for 9, 12, 16, 18, 21 and 24 V: routers, light strips, tool chargers. It is the
     * same for every voltage, so the player may take the wrong adapter; the device then sees that voltage. Since 1.8.
     */
    DC(3.0, 1, false),
    /** Two-pole lead between a solar panel, or a battery of 12 to 48 V, and a power station. The voltage is that of the source. Since 1.7. */
    SOLAR(15.0, 1, false);

    private final double maxAmps;
    private final int lines;
    private final boolean earthed;

    PlugType(double maxAmps, int lines, boolean earthed) {
        this.maxAmps = maxAmps;
        this.lines = lines;
        this.earthed = earthed;
    }

    /** Rated current of one line. The cord takes a little more before it burns. */
    public double maxAmps() {
        return maxAmps;
    }

    /** Whether it carries DC; the others are for AC. Since 1.7. */
    public boolean isDc() {
        return this == USB || this == USB_C || this == DC || this == SOLAR;
    }

    /** 1 or 3. */
    public int lines() {
        return lines;
    }

    /** Whether it carries a protective earth. A device without one is double insulated: its case is never live. */
    public boolean isEarthed() {
        return earthed;
    }

    /** Whether this plug goes into an outlet made for {@code outlet}. */
    public boolean fits(PlugType outlet) {
        return this == outlet || this == EURO && outlet == SCHUKO;
    }
}
