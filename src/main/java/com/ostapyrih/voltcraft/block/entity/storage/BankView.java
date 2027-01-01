package com.ostapyrih.voltcraft.block.entity.storage;

import com.ostapyrih.voltcraft.simulation.generation.MPPTLogic;

/**
 * The packs on a charger's output as one bank. Of several the most delicate sets the voltages and the
 * emptiest decides whether to go on charging. The voltage is read at the packs themselves, so that the drop
 * in the wires does not leave the last percent out.
 */
public final class BankView {
    /** From this charge on a pack counts as full. */
    public static final double FULL = MPPTLogic.BANK_FULL;
    /** Below it a full pack is charged anew. */
    public static final double RECHARGE = MPPTLogic.BANK_RECHARGE;
    /** How much of the missing voltage is added per tick; low enough to settle without overshoot. */
    private static final double SENSE_GAIN = 0.1;
    /** The same for voltage in excess, which has to go faster than the current of a pack that fills up falls. */
    private static final double EXCESS_GAIN = 0.5;
    /** A charger makes up for this much loss in the wires, as a share of the full voltage. */
    private static final double MAX_WIRE_LOSS = 0.05;

    private double fullVolts = Double.POSITIVE_INFINITY;
    private double floatVolts = Double.POSITIVE_INFINITY;
    private double charge = 1.0;
    private double leastMissing = Double.POSITIVE_INFINITY;
    private double missingSum;
    private int measured;
    private boolean stacked;

    /** @param inSeries how many packs like this one lie in series on the output */
    public void add(StorageBank bank, long inSeries) {
        fullVolts = Math.min(fullVolts, inSeries * bank.getFullPackVoltage());
        floatVolts = Math.min(floatVolts, inSeries * bank.getFloatPackVoltage());
        charge = Math.min(charge, bank.getStateOfCharge());
        stacked |= inSeries > 1;
        double volts = Math.abs(bank.getLastTerminalVoltage());
        if (volts > 1.0) {
            double missing = inSeries * (bank.getFullPackVoltage() - volts);
            leastMissing = Math.min(leastMissing, missing);
            missingSum += missing;
            measured++;
        }
    }

    public boolean isEmpty() {
        return Double.isInfinite(fullVolts);
    }

    public double fullVolts() {
        return fullVolts;
    }

    public double floatVolts() {
        return floatVolts;
    }

    /** Charge of the emptiest pack in [0, 1]. */
    public double charge() {
        return charge;
    }

    /** What a charger adds to its voltage for the loss in the wires, after {@code before} in the last tick. */
    public double wireLoss(double before) {
        if (measured == 0) {
            return 0.0;
        }
        // Packs in series have unlike voltages near the end; only their sum counts.
        double missing = stacked ? missingSum / measured : leastMissing;
        return Math.clamp(before + (missing < 0.0 ? EXCESS_GAIN : SENSE_GAIN) * missing, 0.0, MAX_WIRE_LOSS * fullVolts);
    }
}
