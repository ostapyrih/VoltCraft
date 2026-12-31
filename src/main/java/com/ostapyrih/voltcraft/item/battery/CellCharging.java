package com.ostapyrih.voltcraft.item.battery;

import com.ostapyrih.voltcraft.simulation.chemistry.CellCharger;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Applies a {@link CellCharger} to cell items. */
public final class CellCharging {
    private CellCharging() {
    }

    /** Power all cells together would take. */
    public static double wantedWatts(List<ItemStack> cells) {
        return wantedWatts(cells, CellCharger.MAX_BAY_AMPS);
    }

    /** The same with {@code maxAmps} per cell at most. */
    public static double wantedWatts(List<ItemStack> cells, double maxAmps) {
        double watts = 0.0;
        for (ItemStack stack : cells) {
            if (stack.getItem() instanceof BatteryCellItem item) {
                CellCharger.Cell cell = cellOf(stack);
                watts += CellCharger.watts(item.getChemistry(), cell, CellCharger.wantedAmps(item.getChemistry(), cell, maxAmps));
            }
        }
        return watts;
    }

    /** Charges one cell with {@code share} of the current it wants; returns that current. */
    public static double step(ItemStack stack, double share, double seconds, double airC, long now) {
        return step(stack, share, seconds, airC, now, CellCharger.MAX_BAY_AMPS);
    }

    public static double step(ItemStack stack, double share, double seconds, double airC, long now, double maxAmps) {
        if (!(stack.getItem() instanceof BatteryCellItem item)) {
            return 0.0;
        }
        CellCare.settle(stack, now);
        CellCharger.Cell cell = cellOf(stack);
        double amps = share * CellCharger.wantedAmps(item.getChemistry(), cell, maxAmps);
        CellCharger.Cell next = CellCharger.charge(item.getChemistry(), cell, amps, seconds, airC);
        if (amps > 0.0) {
            BatteryCellItem.setCharge(stack, next.charge());
            BatteryCellItem.setHealth(stack, next.health());
        }
        // Whole degrees at rest, so that finished cells stack again.
        double temperature = amps == 0.0 && Math.abs(next.temperatureC() - airC) < 1.0
            ? Math.round(airC) : next.temperatureC();
        if (temperature != cell.temperatureC()) {
            BatteryCellItem.setTemperature(stack, temperature);
        }
        return amps;
    }

    private static CellCharger.Cell cellOf(ItemStack stack) {
        return new CellCharger.Cell(BatteryCellItem.getCharge(stack), BatteryCellItem.getHealth(stack),
            BatteryCellItem.getTemperature(stack));
    }
}
