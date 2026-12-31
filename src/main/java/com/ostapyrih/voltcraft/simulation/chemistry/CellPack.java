package com.ostapyrih.voltcraft.simulation.chemistry;

import com.ostapyrih.voltcraft.simulation.core.GridConstants;

/**
 * The battery inside a power bank or power station. It behaves as {@code n} reference cells of its chemistry that
 * share the power equally. Energy goes in and out in joules of clock time; charge moves
 * {@code STORAGE_TIME_SCALE} times faster, as in every other battery.
 */
public final class CellPack {
    private final BatteryChemistry chemistry;
    private final double cells;
    private CellCharger.Cell cell;

    public CellPack(BatteryChemistry chemistry, double wattHours) {
        this.chemistry = chemistry;
        this.cells = wattHours / (chemistry.getNominalVoltage() * chemistry.getCapacityAmpHours());
        set(chemistry.getFactoryCharge(), 1.0, GridConstants.AMBIENT_C);
    }

    public void set(double charge, double health, double temperatureC) {
        cell = new CellCharger.Cell(Math.clamp(charge, 0.0, 1.0), Math.clamp(health, 0.0, 1.0), temperatureC);
    }

    public double charge() {
        return cell.charge();
    }

    public double health() {
        return cell.health();
    }

    public double temperatureC() {
        return cell.temperatureC();
    }

    /** Energy left, in Wh. */
    public double wattHours() {
        return cells * chemistry.getNominalVoltage() * chemistry.getCapacityAmpHours() * cell.health() * cell.charge();
    }

    public boolean isTooColdToCharge() {
        return cell.temperatureC() < chemistry.getMinChargeTempCelsius();
    }

    public boolean isFrozen() {
        return chemistry.isFrozenAt(cell.temperatureC());
    }

    public void selfDischarge(double factorLeft) {
        cell = new CellCharger.Cell(cell.charge() * factorLeft, cell.health(), cell.temperatureC());
    }

    private double ohms() {
        return BatterySimulation.getInternalResistance(chemistry, cell.charge(), cell.temperatureC(), cell.health());
    }

    private double wantedAmps(double maxWatts) {
        return CellCharger.wantedAmpsOf(chemistry, cell, maxWatts / cells / chemistry.getFullChargeVoltage());
    }

    /** Power it takes from a charger of {@code maxWatts}: less near the end, 0 when full or too cold. */
    public double wantedWatts(double maxWatts) {
        return cells * CellCharger.watts(chemistry, cell, wantedAmps(maxWatts));
    }

    /** Charges for {@code seconds} and returns the joules that did not fit. */
    public double charge(double joules, double seconds, double maxWatts, double airC) {
        double watts = joules / seconds / cells;
        double open = chemistry.chargeVoltageAt(cell.charge());
        double ohms = ohms();
        double offered = (Math.sqrt(open * open + 4.0 * ohms * watts) - open) / (2.0 * ohms);
        double amps = Math.min(offered, wantedAmps(maxWatts));
        double taken = CellCharger.watts(chemistry, cell, amps) * cells * seconds;
        cell = CellCharger.charge(chemistry, cell, amps, seconds, airC);
        if (amps > 0.0 && !isTooColdToCharge() && wantedAmps(maxWatts) == 0.0) {
            cell = new CellCharger.Cell(1.0, cell.health(), cell.temperatureC());
        }
        return Math.max(0.0, joules - taken);
    }

    /** Discharges for {@code seconds} and returns the joules it could not give. */
    public double discharge(double joules, double seconds, double airC) {
        double watts = joules / seconds / cells;
        double open = BatterySimulation.getOpenCircuitVoltage(chemistry, cell.charge());
        double ohms = ohms();
        double root = open * open - 4.0 * ohms * watts;
        double amps = root > 0.0 ? (open - Math.sqrt(root)) / (2.0 * ohms) : open / (2.0 * ohms);
        double most = cell.charge() * 3600.0 * chemistry.getCapacityAmpHours() * Math.max(0.1, cell.health())
            / (seconds * GridConstants.STORAGE_TIME_SCALE);
        amps = isFrozen() ? 0.0 : Math.min(amps, most);
        double moved = most > 0.0 ? cell.charge() * amps / most : 0.0;
        double temperature = BatterySimulation.step(chemistry, amps, seconds, cell.charge(), cell.temperatureC(), cell.health(), airC)
            .newTemperatureCelsius();
        cell = new CellCharger.Cell(Math.max(0.0, cell.charge() - moved),
            Math.max(0.0, cell.health() - moved * BatterySimulation.getWearPerCharge(chemistry)), temperature);
        return Math.max(0.0, joules - amps * (open - amps * ohms) * cells * seconds);
    }
}
