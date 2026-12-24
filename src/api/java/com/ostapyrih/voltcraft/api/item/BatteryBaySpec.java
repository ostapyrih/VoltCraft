package com.ostapyrih.voltcraft.api.item;

import java.util.Objects;

/**
 * Battery compartment of a hand tool: cells of one kind in series.
 *
 * @param cells 1 to 4
 * @param watts what the tool draws while it is on
 * @param minVolts the tool switches off below this
 */
public record BatteryBaySpec(CellSize size, int cells, double watts, double minVolts) {
    public static final int MAX_CELLS = 4;

    public enum Status {
        READY, NO_CELLS, INCOMPLETE, FLAT,
        /** Too cold for these cells; they work again once warm. Since 1.1. */
        FROZEN
    }

    public BatteryBaySpec {
        Objects.requireNonNull(size, "size");
        if (cells < 1 || cells > MAX_CELLS || !(watts >= 0.0) || !(minVolts >= 0.0)) {
            throw new IllegalArgumentException("Need 1 to 4 cells, watts >= 0 and volts >= 0");
        }
    }
}
