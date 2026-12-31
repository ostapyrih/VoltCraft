package com.ostapyrih.voltcraft.block.portable;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;

import java.util.List;

/**
 * Power banks and power stations. Capacity, sockets and solar limits are those of real ones of these sizes; the
 * cases are drawn two to three times larger, so that every port can be clicked. Pixels of the model facing north.
 *
 * @param chargeWatts from a USB cable or a mains cord
 * @param sun null without a solar input
 */
public record PortablePower(BatteryChemistry chemistry, double wattHours, double chargeWatts, double acWatts,
                            double usbAmps, double usbCWatts, double carAmps, Sun sun,
                            double[] from, double[] to, List<Port> ports) {
    /** Limits of the solar input; a car or a battery goes into it as well. */
    public record Sun(double minVolts, double maxVolts, double maxAmps, double maxWatts) {
    }

    /** @param radius half the size of the opening */
    public record Port(PlugType type, double x, double y, double radius) {
        /** The solar input is behind, everything else in front. */
        public boolean isBehind() {
            return type == PlugType.SOLAR;
        }
    }

    public static final double USB_VOLTS = 5.1;
    public static final double CAR_VOLTS = 12.6;
    public static final double MAINS_VOLTS = 230.0;

    public static final PortablePower BANK_SMALL = bank(37.0, 20.0, 1.7, 1.4, 3.0);
    public static final PortablePower BANK_LARGE = bank(74.0, 65.0, 2.2, 1.6, 3.8);

    public static final PortablePower STATION_SMALL = station(256.0, 360.0, 300.0, 60.0, new Sun(11.0, 30.0, 8.0, 110.0),
        new double[]{3.0, 0.0, 4.5}, new double[]{13.0, 8.5, 11.5}, List.of(
            socket(10.6, 2.9), socket(5.4, 2.9), usb(6.8, 6.4), new Port(PlugType.USB_C, 5.4, 6.4, 0.5), car(4.0, 6.4), lead(5.0, 3.0)));
    public static final PortablePower STATION_MEDIUM = station(1024.0, 1200.0, 1800.0, 100.0, new Sun(11.0, 60.0, 15.0, 500.0),
        new double[]{1.5, 0.0, 4.0}, new double[]{14.5, 9.5, 12.0}, List.of(
            socket(12.6, 3.2), socket(9.5, 3.2), socket(6.4, 3.2), socket(3.3, 3.2),
            usb(7.4, 7.2), usb(5.9, 7.2), new Port(PlugType.USB_C, 4.4, 7.2, 0.5), car(2.8, 7.2), lead(4.0, 3.5)));
    public static final PortablePower STATION_LARGE = station(3600.0, 2900.0, 3600.0, 100.0, new Sun(11.0, 150.0, 15.0, 1600.0),
        new double[]{1.0, 0.0, 3.0}, new double[]{15.0, 12.5, 13.0}, List.of(
            socket(12.9, 4.6), socket(9.6, 4.6), socket(6.4, 4.6), socket(3.1, 4.6),
            usb(7.4, 9.4), usb(5.8, 9.4), new Port(PlugType.USB_C, 4.2, 9.4, 0.5), car(2.4, 9.4), lead(4.0, 5.0)));

    private static PortablePower bank(double wattHours, double watts, double halfWidth, double height, double halfLength) {
        return new PortablePower(BatteryChemistry.LI_ION_18650, wattHours, watts, 0.0, 2.1, watts, 0.0, null,
            new double[]{8.0 - halfWidth, 0.0, 8.0 - halfLength}, new double[]{8.0 + halfWidth, height, 8.0 + halfLength},
            List.of(usb(8.0 + 0.5 * halfWidth, 0.5 * height), new Port(PlugType.USB_C, 8.0 - 0.5 * halfWidth, 0.5 * height, 0.5)));
    }

    private static PortablePower station(double wattHours, double chargeWatts, double acWatts, double usbCWatts, Sun sun,
                                         double[] from, double[] to, List<Port> ports) {
        return new PortablePower(BatteryChemistry.LIFEPO4, wattHours, chargeWatts, acWatts, 4.8, usbCWatts, 5.0, sun, from, to, ports);
    }

    private static Port socket(double x, double y) {
        return new Port(PlugType.SCHUKO, x, y, 1.4);
    }

    private static Port usb(double x, double y) {
        return new Port(PlugType.USB, x, y, 0.5);
    }

    private static Port car(double x, double y) {
        return new Port(PlugType.DC_12, x, y, 0.6);
    }

    private static Port lead(double x, double y) {
        return new Port(PlugType.SOLAR, x, y, 0.8);
    }

    public boolean isStation() {
        return acWatts > 0.0;
    }

    /** Whether it has wheels, because nobody carries it far. */
    public boolean isHeavy() {
        return wattHours > 3000.0;
    }

    /** Limit of its USB-C port at a voltage it may ask for; 3 A without the thicker cable. */
    public double usbCAmps(double volts) {
        return volts <= 0.0 ? 0.0 : Math.min(volts >= 20.0 ? 5.0 : 3.0, usbCWatts / volts);
    }

    /** Highest voltage of the USB-C port. */
    public double usbCVolts() {
        return usbCWatts > 45.0 ? 20.0 : 9.0;
    }
}
