package com.ostapyrih.voltcraft.simulation.chemistry;

import com.ostapyrih.voltcraft.simulation.core.GridConstants;

/**
 * One bay of a cell charger: constant current first, then a current that falls off while the cell
 * sits at its full charging voltage, then nothing. Works for lithium and nickel cells alike.
 */
public final class CellCharger {
    /** Half the capacity per hour is gentle for every cell the charger takes. */
    private static final double CHARGE_C_RATE = 0.5;
    public static final double MAX_BAY_AMPS = 2.0;
    /** The cell counts as full once the current has dropped to this share. */
    private static final double END_CURRENT_SHARE = 0.05;

    /** State of a cell after a step. */
    public record Cell(double charge, double health, double temperatureC) {
    }

    private CellCharger() {
    }

    /** Current a cell would take with enough supply; 0 when it is full, too cold or must not be charged. */
    public static double wantedAmps(BatteryChemistry chemistry, Cell cell) {
        return wantedAmps(chemistry, cell, MAX_BAY_AMPS);
    }

    /** The same in a bay that gives {@code maxAmps} at most. */
    public static double wantedAmps(BatteryChemistry chemistry, Cell cell, double maxAmps) {
        return wantedAmpsOf(chemistry, cell, Math.min(maxAmps, CHARGE_C_RATE * chemistry.getCapacityAmpHours()));
    }

    /** The same for a pack whose maker allows {@code bulk} amps per cell. */
    public static double wantedAmpsOf(BatteryChemistry chemistry, Cell cell, double bulk) {
        if (!chemistry.isRechargeable() || cell.charge() >= 1.0
            || cell.temperatureC() < chemistry.getMinChargeTempCelsius()) {
            return 0.0;
        }
        double taper = (chemistry.getFullChargeVoltage() - chemistry.chargeVoltageAt(cell.charge())) / resistance(chemistry, cell);
        return taper <= END_CURRENT_SHARE * bulk ? 0.0 : Math.min(bulk, taper);
    }

    /** Whether the charger takes the cell for full: what is missing is below what it can tell. */
    public static boolean isFull(BatteryChemistry chemistry, Cell cell) {
        return chemistry.isRechargeable() && cell.temperatureC() >= chemistry.getMinChargeTempCelsius()
            && wantedAmps(chemistry, cell) == 0.0;
    }

    /** Power the bay puts into the cell at this current. */
    public static double watts(BatteryChemistry chemistry, Cell cell, double amps) {
        return amps * (chemistry.chargeVoltageAt(cell.charge()) + amps * resistance(chemistry, cell));
    }

    /** Charges for {@code seconds} of clock time; charge moves {@code STORAGE_TIME_SCALE} times faster. */
    public static Cell charge(BatteryChemistry chemistry, Cell cell, double amps, double seconds, double airC) {
        double ampHours = chemistry.getCapacityAmpHours() * Math.max(0.1, cell.health());
        double moved = amps * seconds * GridConstants.STORAGE_TIME_SCALE / 3600.0 / ampHours * chemistry.getChargeEfficiency();
        double temperature = BatterySimulation.step(chemistry, -amps, seconds, cell.charge(), cell.temperatureC(),
            cell.health(), airC).newTemperatureCelsius();
        Cell next = new Cell(Math.min(1.0, cell.charge() + moved),
            Math.max(0.0, cell.health() - moved * BatterySimulation.getWearPerCharge(chemistry)), temperature);
        return amps > 0.0 && isFull(chemistry, next) ? new Cell(1.0, next.health(), temperature) : next;
    }

    private static double resistance(BatteryChemistry chemistry, Cell cell) {
        return BatterySimulation.getInternalResistance(chemistry, cell.charge(), cell.temperatureC(), cell.health());
    }
}
