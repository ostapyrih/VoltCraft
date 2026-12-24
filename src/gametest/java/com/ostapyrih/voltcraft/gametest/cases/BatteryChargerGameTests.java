package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryChargerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.block.storage.BatteryChargerBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The cell charger: fills cells from 5 V or 12 V DC, stops when they are full, and makes no energy. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class BatteryChargerGameTests {
    private static final BlockPos SOURCE = new BlockPos(1, 1, 3);
    private static final BlockPos CHARGER = new BlockPos(6, 1, 3);
    private static final BlockPos PLUS_WIRE = new BlockPos(3, 1, 4);

    /** Minus wire on z = 2, plus wire on z = 4. */
    private static BatteryChargerBlockEntity charger(GameTestHelper context, double volts, double hz, double sourceOhms,
                                                      boolean reversed) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int x = 1; x <= 6; x++) {
            context.setBlock(new BlockPos(x, 1, 2), VoltcraftBlocks.CABLE_COPPER_BARE);
            context.setBlock(new BlockPos(x, 1, 4), VoltcraftBlocks.CABLE_COPPER_BARE);
        }
        context.setBlock(SOURCE, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        var source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE));
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(sourceOhms);
        source.setEnabled(true);
        context.setBlock(CHARGER, VoltcraftBlocks.BATTERY_CHARGER.defaultBlockState()
            .setValue(BatteryChargerBlock.FACING, Direction.WEST));
        TestWires.lead(context, CHARGER, reversed ? 0 : 1, TestWires.at(7, 1, 3), TestWires.at(7, 1, 4), TestWires.at(6, 1, 4));
        TestWires.lead(context, CHARGER, reversed ? 1 : 0, TestWires.at(7, 1, 3), TestWires.at(7, 1, 2), TestWires.at(6, 1, 2));
        return (BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER));
    }

    private static ItemStack cell(Item item, double charge) {
        ItemStack stack = new ItemStack(item);
        BatteryCellItem.setCharge(stack, charge);
        return stack;
    }

    private static void fill(BatteryChargerBlockEntity charger, Item item, double charge) {
        for (int i = 0; i < BatteryChargerBlockEntity.BAYS; i++) {
            charger.setItem(i, cell(item, charge));
        }
    }

    private static CircuitProbe.PortReading reading(GameTestHelper context, BatteryChargerBlockEntity charger) {
        return CircuitProbe.device(GridManager.get(context.getLevel()), charger).getFirst();
    }

    private static void between(GameTestHelper context, double low, double high, double actual, String what) {
        context.assertTrue(actual >= low && actual <= high, what + ": expected " + low + " to " + high + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerFillsCellsFromFiveVolts(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 5.0, 0.0, 0.001, false);
        fill(charger, VoltcraftItems.BATTERY_18650_LI_ION, 0.2);
        context.runAfterDelay(60, () -> {
            CircuitProbe.PortReading in = reading(context, charger);
            between(context, 2.8, 3.05, in.amps(), "USB supply gives 3 A at most");
            between(context, 13.0, 15.1, in.watts(), "watts");
            context.assertTrue(in.fault() == DeviceFault.NONE, "no fault, got " + in.fault());
        });
        context.runAfterDelay(150, () -> {
            // 13.5 W into four 3 Ah cells near 3.7 V for 90 to 150 ticks, 24 times faster than the clock.
            for (int i = 0; i < 4; i++) {
                double gained = BatteryCellItem.getCharge(charger.getItem(i)) - 0.2;
                between(context, 0.0067, 13.6 / 4 * 7.5 * 24 / 3600 / 3.0 / 3.6, gained, "gain of cell " + i);
            }
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerIsFasterFromTwelveVolts(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 12.0, 0.0, 0.001, false);
        fill(charger, VoltcraftItems.BATTERY_18650_LI_ION, 0.5);
        context.runAfterDelay(80, () -> {
            for (int i = 0; i < 4; i++) {
                between(context, 1.45, 1.51, charger.getBayAmps(i), "half the capacity per hour");
            }
            between(context, 24.0, 27.0, reading(context, charger).watts(), "watts");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerStopsWhenCellsAreFull(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 12.0, 0.0, 0.001, false);
        charger.setItem(0, cell(VoltcraftItems.BATTERY_18650_LI_ION, 0.997));
        charger.setItem(1, cell(VoltcraftItems.BATTERY_CELL_NIMH, 0.997));
        charger.setItem(2, cell(VoltcraftItems.BATTERY_CELL_NIMH_AAA, 0.997));
        charger.setItem(3, cell(VoltcraftItems.BATTERY_21700_HIGH_DRAIN, 0.997));
        context.runAfterDelay(190, () -> {
            for (int i = 0; i < 4; i++) {
                context.assertTrue(BatteryCellItem.getCharge(charger.getItem(i)) == 1.0, "cell " + i + " is full, got "
                    + BatteryCellItem.getCharge(charger.getItem(i)));
            }
            between(context, 0.0, 0.001, reading(context, charger).amps(), "nothing drawn for full cells");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerRefusesWrongSupply(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 5.0, 0.0, 0.001, true);
        fill(charger, VoltcraftItems.BATTERY_CELL_NIMH, 0.5);
        context.runAfterDelay(40, () -> {
            refused(context, charger, DeviceFault.REVERSED);
            charger(context, 24.0, 0.0, 0.001, false);
            fill((BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER)),
                VoltcraftItems.BATTERY_CELL_NIMH, 0.5);
        });
        context.runAfterDelay(80, () -> {
            refused(context, (BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER)), DeviceFault.OVERVOLTAGE);
            ((CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE))).setVoltage(3.0);
        });
        context.runAfterDelay(120, () -> {
            refused(context, (BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER)), DeviceFault.UNDERVOLTAGE);
            var live = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOURCE));
            live.setVoltage(5.0);
            live.setFrequency(50.0);
        });
        context.runAfterDelay(160, () -> {
            refused(context, (BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER)), DeviceFault.WRONG_CURRENT);
            context.succeed();
        });
    }

    private static void refused(GameTestHelper context, BatteryChargerBlockEntity charger, DeviceFault fault) {
        CircuitProbe.PortReading in = reading(context, charger);
        context.assertTrue(in.fault() == fault, "expected " + fault + ", got " + in.fault());
        between(context, 0.0, 0.001, in.amps(), fault + " draws nothing");
        between(context, 0.5, 0.5, BatteryCellItem.getCharge(charger.getItem(0)), fault + " leaves the cell alone");
    }

    /** 5 V through 1 ohm can give 6 W at best; the charger settles there instead of dropping out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerEasesOffOnWeakSupply(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 5.0, 0.0, 1.0, false);
        fill(charger, VoltcraftItems.BATTERY_18650_LI_ION, 0.2);
        double[] lowest = {99.0};
        for (int t = 60; t < 160; t += 5) {
            context.runAfterDelay(t, () -> lowest[0] = Math.min(lowest[0], reading(context, charger).volts()));
        }
        context.runAfterDelay(170, () -> {
            between(context, 4.0, 5.0, lowest[0], "supply never collapses");
            context.assertTrue(BatteryCellItem.getCharge(charger.getItem(0)) > 0.2, "and still charges");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testChargerStopsWithoutOneWire(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 5.0, 0.0, 0.001, false);
        fill(charger, VoltcraftItems.BATTERY_CELL_NIMH, 0.2);
        double[] charge = new double[1];
        context.runAfterDelay(40, () -> context.setBlock(PLUS_WIRE, Blocks.AIR));
        context.runAfterDelay(55, () -> charge[0] = BatteryCellItem.getCharge(charger.getItem(0)));
        context.runAfterDelay(90, () -> {
            context.assertTrue(charge[0] > 0.2, "charged while whole");
            between(context, charge[0], charge[0], BatteryCellItem.getCharge(charger.getItem(0)), "no charge without a wire");
            context.assertTrue(reading(context, charger).fault() == DeviceFault.NO_RETURN_PATH, "and the meter says why");
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testChargerWindowTakesOnlyRechargeableCells(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context, 5.0, 0.0, 0.001, false);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, new ItemStack(VoltcraftItems.BATTERY_CELL_NIMH, 6));
        player.getInventory().setItem(10, new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE, 2));
        var menu = (BatteryChargerScreenHandler) charger.createMenu(1, player.getInventory(), player);
        menu.clicked(5, 0, ClickType.QUICK_MOVE, player);
        context.assertTrue(charger.isEmpty() && player.getInventory().getItem(10).getCount() == 2, "alkaline cells stay out");
        menu.clicked(4, 0, ClickType.QUICK_MOVE, player);
        context.assertTrue(player.getInventory().getItem(9).getCount() == 2, "four of six go in");
        for (int i = 0; i < 4; i++) {
            context.assertTrue(charger.getItem(i).getCount() == 1, "one cell per bay");
        }
        var saved = charger.saveWithoutMetadata(context.getLevel().registryAccess());
        charger.clearContent();
        charger.loadWithComponents(saved, context.getLevel().registryAccess());
        context.assertTrue(charger.getItem(3).is(VoltcraftItems.BATTERY_CELL_NIMH), "cells survive a reload");
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testRackAveragesCellTemperature(GameTestHelper context) {
        context.setBlock(CHARGER, VoltcraftBlocks.BATTERY_RACK_MODULAR.defaultBlockState());
        var rack = (BatteryRackBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER));
        for (int i = 0; i < 2; i++) {
            ItemStack stack = cell(VoltcraftItems.BATTERY_18650_LI_ION, 0.5);
            BatteryCellItem.setTemperature(stack, 40.0);
            rack.setItem(i, stack);
        }
        between(context, 39.9, 40.1, rack.getAverageTemperatureCelsius(), "temperature");
        context.succeed();
    }
}
