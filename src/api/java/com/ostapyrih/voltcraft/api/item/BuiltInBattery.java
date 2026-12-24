package com.ostapyrih.voltcraft.api.item;

import java.util.Objects;

/**
 * Rechargeable pack that belongs to an item: sealed inside a phone or laptop, or a clip-on pack.
 *
 * @param ampHours capacity as printed on the pack; a 1990 phone has about 0.8, a modern one 4.5
 * @param cellsInSeries 1 lithium cell for a modern phone (3.7 V), 5 or 6 nickel cells for an old one (6 to 7.2 V)
 */
public record BuiltInBattery(Chemistry chemistry, double ampHours, int cellsInSeries) {
    public enum Chemistry {
        NICD(1.2), NIMH(1.2), LI_ION(3.7);

        private final double cellVolts;

        Chemistry(double cellVolts) {
            this.cellVolts = cellVolts;
        }

        /** Nominal voltage of one cell. */
        public double cellVolts() {
            return cellVolts;
        }
    }

    public BuiltInBattery {
        Objects.requireNonNull(chemistry, "chemistry");
        if (!(ampHours > 0.0) || !Double.isFinite(ampHours) || cellsInSeries < 1) {
            throw new IllegalArgumentException("Need capacity > 0 and at least one cell");
        }
    }

    public double nominalVolts() {
        return chemistry.cellVolts() * cellsInSeries;
    }

    public double wattHours() {
        return ampHours * nominalVolts();
    }
}
