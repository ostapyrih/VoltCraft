package com.ostapyrih.voltcraft.device;

import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.api.item.BuiltInBattery;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import com.ostapyrih.voltcraft.simulation.chemistry.CellCharger;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import net.minecraft.world.item.ItemStack;

/**
 * Battery of an item from another mod. A pack of {@code n} cells with {@code k} times the capacity of the
 * loose cell of its chemistry behaves as {@code n * k} such cells sharing the power equally.
 */
public final class PackPhysics {
    private PackPhysics() {
    }

    public static BatteryChemistry cell(BuiltInBattery pack) {
        return switch (pack.chemistry()) {
            case NICD -> BatteryChemistry.NICD;
            case NIMH -> BatteryChemistry.NIMH;
            case LI_ION -> BatteryChemistry.LI_ION_18650;
        };
    }

    private static double cells(BuiltInBattery pack) {
        return pack.cellsInSeries() * pack.ampHours() / cell(pack).getCapacityAmpHours();
    }

    static double charge(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE,
            BatteryChemistry.LI_ION_18650.getFactoryCharge()), 0.0, 1.0);
    }

    static double health(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(VoltcraftDataComponents.BATTERY_HEALTH, 1.0), 0.0, 1.0);
    }

    private static double ohms(BatteryChemistry cell, ItemStack stack) {
        return BatterySimulation.getInternalResistance(cell, charge(stack), BatteryCellItem.getTemperature(stack), health(stack));
    }

    /** Current of one cell at this pack power, or NaN when the cells cannot give it. */
    private static double amps(ItemStack stack, BuiltInBattery pack, double watts) {
        BatteryChemistry cell = cell(pack);
        double open = BatterySimulation.getOpenCircuitVoltage(cell, charge(stack));
        double ohms = ohms(cell, stack);
        return (open - Math.sqrt(open * open - 4.0 * ohms * watts / cells(pack))) / (2.0 * ohms);
    }

    private static boolean isFrozen(ItemStack stack, BuiltInBattery pack) {
        return cell(pack).isFrozenAt(BatteryCellItem.getTemperature(stack));
    }

    static double volts(ItemStack stack, BuiltInBattery pack, double watts) {
        double amps = amps(stack, pack, Math.max(0.0, watts));
        BatteryChemistry cell = cell(pack);
        return charge(stack) <= 0.0 || Double.isNaN(amps) || isFrozen(stack, pack) ? 0.0 : pack.cellsInSeries()
            * (BatterySimulation.getOpenCircuitVoltage(cell, charge(stack)) - amps * ohms(cell, stack));
    }

    static boolean drain(ItemStack stack, BuiltInBattery pack, double watts, double seconds) {
        if (isFrozen(stack, pack)) {
            return false;
        }
        if (!(watts > 0.0)) {
            return charge(stack) > 0.0;
        }
        BatteryChemistry cell = cell(pack);
        double amps = amps(stack, pack, watts);
        if (Double.isNaN(amps)) {
            return false;
        }
        double charge = charge(stack);
        double used = amps * seconds / 3600.0 / (cell.getCapacityAmpHours() * Math.max(0.1, health(stack)));
        double taken = Math.min(used, charge);
        stack.set(VoltcraftDataComponents.BATTERY_CHARGE, charge - taken);
        stack.set(VoltcraftDataComponents.BATTERY_HEALTH, health(stack) - taken * BatterySimulation.getWearPerCharge(cell));
        return used <= charge;
    }

    private static CellCharger.Cell state(ItemStack stack) {
        return new CellCharger.Cell(charge(stack), health(stack), BatteryCellItem.getTemperature(stack));
    }

    static double chargingWatts(ItemStack stack, BuiltInBattery pack) {
        BatteryChemistry cell = cell(pack);
        return cells(pack) * CellCharger.watts(cell, state(stack), CellCharger.wantedAmps(cell, state(stack)));
    }

    static double charge(ItemStack stack, BuiltInBattery pack, double watts, double seconds) {
        double wanted = chargingWatts(stack, pack);
        if (!(watts > 0.0) || !(wanted > 0.0)) {
            return 0.0;
        }
        BatteryChemistry cell = cell(pack);
        double share = Math.min(1.0, watts / wanted);
        CellCharger.Cell next = CellCharger.charge(cell, state(stack), share * CellCharger.wantedAmps(cell, state(stack)),
            seconds / GridConstants.STORAGE_TIME_SCALE, BatteryCellItem.getTemperature(stack));
        stack.set(VoltcraftDataComponents.BATTERY_CHARGE, next.charge());
        stack.set(VoltcraftDataComponents.BATTERY_HEALTH, next.health());
        return share * wanted;
    }
}
