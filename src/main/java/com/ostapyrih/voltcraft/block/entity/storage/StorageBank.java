package com.ostapyrih.voltcraft.block.entity.storage;

/** What a charger learns from a pack's BMS. */
public interface StorageBank {

    /** Nominal pack voltage, 0 when the bank holds no cells. */
    double getNominalPackVoltage();

    /** Voltage at which the pack is full; a charger holds it and lets the current taper off. */
    double getFullPackVoltage();

    /** Voltage that keeps a full pack full while the charger carries the loads. */
    double getFloatPackVoltage();

    /** Voltage across the pack in the last tick. */
    double getLastTerminalVoltage();

    /** Charge in [0, 1]. */
    double getStateOfCharge();
}
