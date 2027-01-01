package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Cells that age on the shelf and suffer in frost. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class CellCareGameTests {
    private static final long DAY = 24000L;
    private static final BlockPos BATTERY = new BlockPos(5, 1, 3);
    private static final BlockPos SOURCE = new BlockPos(2, 1, 3);

    private static void near(GameTestHelper context, double expected, double actual, double tolerance, String what) {
        context.assertTrue(Math.abs(expected - actual) <= tolerance, what + ": expected " + expected + ", got " + actual);
    }

    private static double afterMonth(Item item) {
        ItemStack stack = new ItemStack(item);
        BatteryCellItem.setCharge(stack, 1.0);
        CellCare.settle(stack, 1000L * DAY);
        CellCare.settle(stack, 1030L * DAY);
        return BatteryCellItem.getCharge(stack);
    }

    @GameTest(template = "empty")
    public void testCellsLoseChargeInAChest(GameTestHelper context) {
        near(context, 0.70, afterMonth(VoltcraftItems.BATTERY_CELL_NIMH), 1e-6, "NiMH");
        near(context, 1.0, afterMonth(VoltcraftItems.BATTERY_CELL_ALKALINE), 0.01, "alkaline");
        ItemStack today = new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE);
        ItemStack later = today.copy();
        CellCare.settle(today, 5L * DAY + 10L);
        CellCare.settle(later, 7L * DAY + 500L);
        context.assertTrue(ItemStack.isSameItemSameComponents(today, later), "cells of the same week stack");
        context.succeed();
    }

    /** Charged from a source of 4 V per lithium iron phosphate cell, at the given temperature. */
    private static BatteryBlockEntity charge(GameTestHelper context, Block block, double celsius) {
        for (int x = 2; x <= 5; x++) {
            context.setBlock(new BlockPos(x, 1, 2), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(x, 1, 4), VoltcraftGameTestMod.bareCable);
        }
        context.setBlock(BATTERY, block.defaultBlockState().setValue(BatteryBlock.FACING, Direction.NORTH));
        var battery = (BatteryBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(BATTERY));
        battery.setStateArray(new double[]{0.5, celsius, 1.0});
        context.setBlock(SOURCE, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        var source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE));
        source.setVoltage(battery.getFullPackVoltage());
        source.setFrequency(0.0);
        source.setInternalResistance(0.5);
        source.setEnabled(true);
        return battery;
    }

    @GameTest(template = "empty")
    public void testLithiumIronPhosphateTakesNoChargeInFrost(GameTestHelper context) {
        BatteryBlockEntity battery = charge(context, VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4, -5.0);
        context.runAfterDelay(20, () -> {
            context.assertTrue(battery.getTemperatureCelsius() < 0.0, "still cold, " + battery.getTemperatureCelsius());
            near(context, 0.0, battery.getLastCurrentAmps(), 0.01, "current into a frozen LiFePO4");
            context.assertTrue(CircuitProbe.device(GridManager.get(context.getLevel()), battery).getFirst().fault()
                == DeviceFault.TOO_COLD, "the meter names the cold");
            battery.setStateArray(new double[]{0.5, 10.0, 1.0});
        });
        context.runAfterDelay(30, () -> {
            context.assertTrue(battery.getLastCurrentAmps() < -1.0, "charges when warm, " + battery.getLastCurrentAmps());
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testTitanateChargesInFrost(GameTestHelper context) {
        BatteryBlockEntity battery = charge(context, VoltcraftBlocks.BATTERY_BLOCK_LTO, -10.0);
        context.runAfterDelay(20, () -> {
            context.assertTrue(battery.getTemperatureCelsius() < 0.0, "still cold, " + battery.getTemperatureCelsius());
            context.assertTrue(battery.getLastCurrentAmps() < -1.0, "charges, " + battery.getLastCurrentAmps());
            context.succeed();
        });
    }

    /** The chunk was away for 30 days, then the block catches up. */
    @GameTest(template = "empty")
    public void testBlockBatteryAgesWhileUnloaded(GameTestHelper context) {
        context.setBlock(BATTERY, VoltcraftBlocks.BATTERY_BLOCK_NIMH);
        var battery = (BatteryBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(BATTERY));
        battery.setStateArray(new double[]{1.0, 20.0, 1.0});
        var tag = battery.saveWithoutMetadata(context.getLevel().registryAccess());
        // Game time cannot be negative, so 30 days ago is written as a shorter time when the world is young.
        long ago = Math.min(30L * DAY, context.getLevel().getGameTime());
        tag.putLong("aged_at", context.getLevel().getGameTime() - ago);
        battery.loadWithComponents(tag, context.getLevel().registryAccess());
        context.runAfterDelay(5, () -> {
            double expected = Math.pow(0.7, ago / (30.0 * DAY));
            near(context, expected, battery.getStateArray()[BatteryElement.STATE_SOC], 1e-3, "charge");
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testRackCellsAge(GameTestHelper context) {
        context.setBlock(BATTERY, VoltcraftBlocks.BATTERY_RACK_MODULAR);
        var rack = (BatteryRackBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(BATTERY));
        ItemStack cell = new ItemStack(VoltcraftItems.BATTERY_CELL_NIMH);
        BatteryCellItem.setCharge(cell, 1.0);
        cell.set(VoltcraftDataComponents.BATTERY_CHECKED_AT, -30L * DAY);
        rack.setItem(0, cell);
        context.runAfterDelay(25, () -> {
            near(context, 0.7, rack.getStateOfCharge(), 0.02, "charge of the rack");
            near(context, 0.7, BatteryCellItem.getCharge(rack.getItem(0)), 0.02, "charge of the cell");
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testAlkalineToolFailsInDeepFrost(GameTestHelper context) {
        ItemStack meter = new ItemStack(VoltcraftItems.MULTIMETER);
        ItemStack cell = new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE);
        BatteryBay.setCells(meter, List.of(cell.copy(), cell.copy()));
        BatteryPowered tool = (BatteryPowered) meter.getItem();
        context.assertTrue(tool.batteryStatus(meter, 20) == BatteryBaySpec.Status.READY, "works when warm");
        BatteryCellItem.setTemperature(cell, -25.0);
        BatteryBay.setCells(meter, List.of(cell.copy(), cell.copy()));
        context.assertTrue(tool.batteryStatus(meter, 20) == BatteryBaySpec.Status.FROZEN, "frozen");
        context.succeed();
    }
}
