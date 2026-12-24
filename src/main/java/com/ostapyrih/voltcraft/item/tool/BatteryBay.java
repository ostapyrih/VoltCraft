package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

/**
 * Battery compartment of a powered hand tool: one 18650, two alkaline or zinc-carbon cells,
 * or three NiMH or NiCd cells in series. The cells are kept as whole items.
 */
public final class BatteryBay {
    public static final int SLOTS = 3;
    /** Meters run on from two nearly spent 1.5 V cells, about 1 V each. */
    public static final double MIN_VOLTS = 2.0;

    public enum Status { READY, NO_CELLS, INCOMPLETE, FLAT }

    private BatteryBay() {
    }

    /** Cells of this chemistry the bay takes in series; 0 if they do not fit. */
    public static int cellsNeeded(BatteryChemistry chemistry) {
        return switch (chemistry) {
            case LI_ION_18650 -> 1;
            case ALKALINE, ZINC_CARBON -> 2;
            case NIMH, NICD -> 3;
            default -> 0;
        };
    }

    /** Whether {@code cell} may join {@code others}: same chemistry and still room for it. */
    public static boolean accepts(ItemStack cell, List<ItemStack> others) {
        if (!(cell.getItem() instanceof BatteryCellItem item)) {
            return false;
        }
        int present = 0;
        for (ItemStack other : others) {
            if (!other.isEmpty()) {
                if (other.getItem() != cell.getItem()) {
                    return false;
                }
                present++;
            }
        }
        return present < cellsNeeded(item.getChemistry());
    }

    public static NonNullList<ItemStack> cells(ItemStack tool) {
        NonNullList<ItemStack> cells = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        tool.getOrDefault(VoltcraftDataComponents.BATTERY_BAY, ItemContainerContents.EMPTY).copyInto(cells);
        return cells;
    }

    public static void setCells(ItemStack tool, List<ItemStack> cells) {
        tool.set(VoltcraftDataComponents.BATTERY_BAY, ItemContainerContents.fromItems(cells));
    }

    /** Voltage of the bay while the tool draws {@code amps}. */
    public static double volts(List<ItemStack> cells, double amps) {
        double volts = 0.0;
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                double charge = BatteryCellItem.getCharge(cell);
                volts += BatterySimulation.getOpenCircuitVoltage(item.getChemistry(), charge)
                    - amps * BatterySimulation.getInternalResistance(item.getChemistry(), charge,
                        BatteryCellItem.getTemperature(cell), BatteryCellItem.getHealth(cell));
            }
        }
        return volts;
    }

    /** Whether the bay can feed {@code amps} for {@code seconds} of cell time. */
    public static Status status(List<ItemStack> cells, double amps, double seconds) {
        int present = 0;
        int needed = 0;
        boolean flat = false;
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                present++;
                needed = cellsNeeded(item.getChemistry());
                flat |= BatteryCellItem.getCharge(cell) < chargeUsed(cell, item, amps, seconds);
            }
        }
        if (present == 0) {
            return Status.NO_CELLS;
        }
        if (present < needed) {
            return Status.INCOMPLETE;
        }
        return flat || volts(cells, amps) < MIN_VOLTS ? Status.FLAT : Status.READY;
    }

    /** Takes the charge out of every cell of the series string. */
    public static void drain(ItemStack tool, double amps, double seconds) {
        List<ItemStack> cells = cells(tool);
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                double used = chargeUsed(cell, item, amps, seconds);
                BatteryCellItem.setCharge(cell, BatteryCellItem.getCharge(cell) - used);
                if (item.getChemistry().isRechargeable()) {
                    BatteryCellItem.setHealth(cell, BatteryCellItem.getHealth(cell)
                        - used * BatterySimulation.getWearPerCharge(item.getChemistry()));
                }
            }
        }
        setCells(tool, cells);
    }

    private static double chargeUsed(ItemStack cell, BatteryCellItem item, double amps, double seconds) {
        double ampHours = item.getChemistry().getCapacityAmpHours() * Math.max(0.1, BatteryCellItem.getHealth(cell));
        return amps * seconds / 3600.0 / ampHours;
    }
}
