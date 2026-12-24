package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.api.item.CellSize;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.chemistry.BatterySimulation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Battery compartment of a {@link BatteryPowered} tool: whole cell items of one kind, in series. */
public final class BatteryBay {
    private static final BatteryBaySpec NONE = new BatteryBaySpec(CellSize.AA, 1, 0.0, 0.0);

    private BatteryBay() {
    }

    /** Size of the loose cells of this chemistry, or null if it comes only as a block. */
    @Nullable
    private static CellSize sizeOf(BatteryChemistry chemistry) {
        return switch (chemistry) {
            case ALKALINE, ZINC_CARBON, NIMH, NICD -> CellSize.AA;
            case ALKALINE_AAA, NIMH_AAA -> CellSize.AAA;
            case LI_ION_18650 -> CellSize.LI_ION_18650;
            case LI_ION_21700 -> CellSize.LI_ION_21700;
            case COIN_CR2032 -> CellSize.CR2032;
            case LITHIUM_THIONYL -> CellSize.LI_SOCL2;
            case LIFEPO4, LEAD_ACID, LTO -> null;
        };
    }

    public static BatteryBaySpec spec(ItemStack tool) {
        return tool.getItem() instanceof BatteryPowered powered ? powered.batteryBay() : NONE;
    }

    /** Whether {@code cell} may join {@code others}: right size, same kind and still room for it. */
    public static boolean accepts(BatteryBaySpec spec, ItemStack cell, List<ItemStack> others) {
        if (!(cell.getItem() instanceof BatteryCellItem item) || sizeOf(item.getChemistry()) != spec.size()) {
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
        return present < spec.cells();
    }

    public static NonNullList<ItemStack> cells(ItemStack tool) {
        NonNullList<ItemStack> cells = NonNullList.withSize(spec(tool).cells(), ItemStack.EMPTY);
        tool.getOrDefault(VoltcraftDataComponents.BATTERY_BAY, ItemContainerContents.EMPTY).copyInto(cells);
        return cells;
    }

    public static void setCells(ItemStack tool, List<ItemStack> cells) {
        tool.set(VoltcraftDataComponents.BATTERY_BAY, ItemContainerContents.fromItems(cells));
    }

    /** Voltage of the bay while the tool draws {@code watts}. */
    public static double volts(List<ItemStack> cells, double watts) {
        if (frozen(cells)) {
            return 0.0;
        }
        double amps = amps(cells, watts);
        double volts = 0.0;
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                double charge = BatteryCellItem.getCharge(cell);
                volts += BatterySimulation.getOpenCircuitVoltage(item.getChemistry(), charge)
                    - amps * BatterySimulation.getInternalResistance(item.getChemistry(), charge,
                        BatteryCellItem.getTemperature(cell), BatteryCellItem.getHealth(cell));
            }
        }
        return Math.max(0.0, volts);
    }

    private static boolean frozen(List<ItemStack> cells) {
        return cells.stream().anyMatch(cell -> cell.getItem() instanceof BatteryCellItem item
            && item.getChemistry().isFrozenAt(BatteryCellItem.getTemperature(cell)));
    }

    /** Current at the open-circuit voltage; it grows as the cells run down. */
    private static double amps(List<ItemStack> cells, double watts) {
        double open = 0.0;
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                open += BatterySimulation.getOpenCircuitVoltage(item.getChemistry(), BatteryCellItem.getCharge(cell));
            }
        }
        return watts / Math.max(1.0, open);
    }

    /** Whether the bay can feed {@code watts} for {@code seconds} of cell time. */
    public static BatteryBaySpec.Status status(List<ItemStack> cells, BatteryBaySpec spec, double watts, double seconds) {
        double amps = amps(cells, watts);
        int present = 0;
        boolean flat = false;
        for (ItemStack cell : cells) {
            if (cell.getItem() instanceof BatteryCellItem item) {
                present++;
                flat |= BatteryCellItem.getCharge(cell) < chargeUsed(cell, item, amps, seconds);
            }
        }
        if (present == 0) {
            return BatteryBaySpec.Status.NO_CELLS;
        }
        if (present < spec.cells()) {
            return BatteryBaySpec.Status.INCOMPLETE;
        }
        if (frozen(cells)) {
            return BatteryBaySpec.Status.FROZEN;
        }
        return flat || volts(cells, watts) < spec.minVolts() ? BatteryBaySpec.Status.FLAT : BatteryBaySpec.Status.READY;
    }

    public static double weakestCharge(List<ItemStack> cells) {
        return cells.stream().mapToDouble(cell -> cell.isEmpty() ? 0.0 : BatteryCellItem.getCharge(cell)).min().orElse(0.0);
    }

    /** Takes the charge out of every cell of the series string. */
    public static void drain(ItemStack tool, double watts, double seconds) {
        List<ItemStack> cells = cells(tool);
        double amps = amps(cells, watts);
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
