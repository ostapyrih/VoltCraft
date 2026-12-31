package com.ostapyrih.voltcraft.item.battery;

import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.api.item.RechargeableItem;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.device.PackPhysics;
import com.ostapyrih.voltcraft.item.PowerStationItem;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.simulation.chemistry.BatteryChemistry;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What time and air do to stored cells. Nothing ticks in a chest: a cell remembers when its charge was last
 * right, and the loss since then is taken when somebody handles it.
 */
public final class CellCare {
    private static final long DAY_TICKS = 24000L;
    /** Loss that is worth writing down. Cells made within one such period stay equal and stack. */
    private static final double SMALLEST_LOSS = 0.005;
    /** A bare 18650 takes about 15 minutes to follow the air: 37.5 s of play. */
    private static final double AIR_TIME_CONSTANT_S = 900.0 / GridConstants.STORAGE_TIME_SCALE;
    private static final int INTERVAL_TICKS = 20;

    private CellCare() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, event -> {
            Player player = event.getEntity();
            if (!player.level().isClientSide() && player.level().getGameTime() % INTERVAL_TICKS == 0) {
                double air = AmbientTemperature.now(player.level(), player.blockPosition());
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    carry(player.getInventory().getItem(i), player.level(), air);
                }
            }
        });
    }

    /** One second in the pocket of a player. */
    public static void carry(ItemStack stack, Level level, double airC) {
        if (stack.getItem() instanceof BatteryPowered) {
            List<ItemStack> cells = BatteryBay.cells(stack);
            boolean changed = false;
            for (ItemStack cell : cells) {
                changed |= settle(cell, level.getGameTime()) | followAir(cell, airC);
            }
            if (changed) {
                BatteryBay.setCells(stack, cells);
            }
        } else {
            settle(stack, level.getGameTime());
            if (stack.getItem() instanceof BatteryCellItem || stack.getItem() instanceof RechargeableItem
                || stack.getItem() instanceof PowerStationItem) {
                followAir(stack, airC);
            }
        }
    }

    @Nullable
    private static BatteryChemistry chemistryOf(ItemStack stack) {
        if (stack.getItem() instanceof BatteryCellItem cell) {
            return cell.getChemistry();
        }
        if (stack.getItem() instanceof RechargeableItem item) {
            return PackPhysics.cell(item.builtInBattery());
        }
        Block block = stack.getItem() instanceof BlockItem item ? item.getBlock() : null;
        return block instanceof BatteryBlock battery ? battery.getChemistry()
            : block instanceof PortablePowerBlock station ? station.model().chemistry() : null;
    }

    /** Takes off what the cell has lost by itself up to now. True when the stack changed. */
    public static boolean settle(ItemStack stack, long now) {
        BatteryChemistry chemistry = chemistryOf(stack);
        if (chemistry == null) {
            return false;
        }
        long period = periodTicks(chemistry);
        long mark = Math.floorDiv(now, period) * period;
        Long last = stack.get(VoltcraftDataComponents.BATTERY_CHECKED_AT);
        if (last != null && last >= mark) {
            return false;
        }
        if (last != null) {
            stack.set(VoltcraftDataComponents.BATTERY_CHARGE,
                charge(stack, chemistry) * chemistry.keptAfterDays((mark - last) / (double) DAY_TICKS));
        }
        stack.set(VoltcraftDataComponents.BATTERY_CHECKED_AT, mark);
        return true;
    }

    private static double charge(ItemStack stack, BatteryChemistry chemistry) {
        return Math.clamp(stack.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE, chemistry.getFactoryCharge()), 0.0, 1.0);
    }

    private static long periodTicks(BatteryChemistry chemistry) {
        double daily = 1.0 - chemistry.keptAfterDays(1.0);
        return Math.max(1L, Math.round(SMALLEST_LOSS / daily)) * DAY_TICKS;
    }

    /** Factor left of the charge of a block battery after {@code ticks}. */
    public static double kept(BatteryChemistry chemistry, long ticks) {
        return chemistry.keptAfterDays(ticks / (double) DAY_TICKS);
    }

    private static boolean followAir(ItemStack stack, double air) {
        if (stack.isEmpty()) {
            return false;
        }
        double temp = BatteryCellItem.getTemperature(stack);
        double next = temp + (air - temp) / AIR_TIME_CONSTANT_S;
        // Whole degrees at rest, so that cells lying in one place stay stackable.
        next = Math.abs(next - air) < 1.0 ? Math.round(air) : next;
        if (next == temp) {
            return false;
        }
        BatteryCellItem.setTemperature(stack, next);
        return true;
    }
}
