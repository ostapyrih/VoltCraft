package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.device.UsbAdapter;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryChargerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryRackBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.screen.handler.BatteryChargerScreenHandler;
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

/** The USB adapter in a socket and the cell charger on its cable: 230 V to full cells, and no energy from nothing. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class BatteryChargerGameTests {
    private static final BlockPos SOCKET = new BlockPos(2, 1, 6);
    private static final BlockPos CHARGER = new BlockPos(2, 1, 4);

    /** A live socket and a charger beside it, not joined yet. */
    private static BatteryChargerBlockEntity charger(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
            }
        }
        for (int x = 0; x < 4; x++) {
            context.setBlock(new BlockPos(x, 1, 7), Blocks.SMOOTH_STONE);
        }
        EarthingGameTests.source(context, new BlockPos(0, 1, 5));
        EarthingGameTests.mains(context, new BlockPos(0, 1, 6), Direction.DOWN);
        EarthingGameTests.mains(context, new BlockPos(0, 1, 6), Direction.SOUTH);
        EarthingGameTests.mains(context, new BlockPos(1, 1, 6), Direction.SOUTH);
        context.setBlock(SOCKET, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        context.setBlock(CHARGER, VoltcraftBlocks.BATTERY_CHARGER);
        return (BatteryChargerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER));
    }

    private static OutletBlockEntity socket(GameTestHelper context) {
        return (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOCKET));
    }

    private static String cable(GameTestHelper context, PlugType type) {
        return Plugs.plugIn(context.getLevel(), socket(context), 0, context.absolutePos(CHARGER), type);
    }

    private static BatteryChargerBlockEntity plugged(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context);
        context.assertTrue(Plugs.putAdapter(context.getLevel(), socket(context), 0) == null, "the adapter goes in");
        String problem = cable(context, PlugType.USB);
        context.assertTrue(problem == null, "cable: " + problem);
        return charger;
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

    private static PortReading reading(BatteryChargerBlockEntity charger) {
        return charger.getElectricalDevice().input().reading();
    }

    private static void between(GameTestHelper context, double low, double high, double actual, String what) {
        context.assertTrue(actual >= low && actual <= high, what + ": expected " + low + " to " + high + ", got " + actual);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerFillsFourCellsFromUsb(GameTestHelper context) {
        BatteryChargerBlockEntity charger = plugged(context);
        fill(charger, VoltcraftItems.BATTERY_18650_LI_ION, 0.2);
        double[] before = new double[1];
        context.runAfterDelay(80, () -> {
            between(context, 4.5, 4.8, reading(charger).volts(), "volts at the end of the cable");
            between(context, 7.0, 8.6, reading(charger).watts(), "watts");
            UsbAdapter adapter = socket(context).outletBank().adapter(0);
            between(context, 1.5, 2.0, adapter.outputAmps(), "amps from the adapter");
            between(context, 0.98, 1.02, adapter.watts() * UsbAdapter.EFFICIENCY
                / (adapter.outputVolts() * adapter.outputAmps() + UsbAdapter.IDLE_WATTS * UsbAdapter.EFFICIENCY), "energy from the mains");
            for (int i = 0; i < 4; i++) {
                between(context, 0.45, 0.501, charger.getBayAmps(i), "a quarter of 2 A in bay " + i);
                context.assertTrue(charger.getLamp(i) == BatteryChargerBlockEntity.Lamp.CHARGING, "red lamp " + i);
            }
            before[0] = BatteryCellItem.getCharge(charger.getItem(0));
        });
        context.runAfterDelay(180, () -> {
            // 5 s at 0.5 A into 3 Ah, 24 times faster than the clock.
            double most = 0.5 * 5.5 * 24 / 3600 / 3.0;
            between(context, 0.75 * most, most, BatteryCellItem.getCharge(charger.getItem(0)) - before[0], "gain");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerGivesOneCellMore(GameTestHelper context) {
        BatteryChargerBlockEntity charger = plugged(context);
        charger.setItem(2, cell(VoltcraftItems.BATTERY_18650_LI_ION, 0.3));
        context.runAfterDelay(80, () -> {
            between(context, 1.45, 1.51, charger.getBayAmps(2), "half the capacity per hour");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerStopsWhenCellsAreFull(GameTestHelper context) {
        BatteryChargerBlockEntity charger = plugged(context);
        charger.setItem(0, cell(VoltcraftItems.BATTERY_18650_LI_ION, 0.999));
        charger.setItem(1, cell(VoltcraftItems.BATTERY_CELL_NIMH, 0.999));
        charger.setItem(2, cell(VoltcraftItems.BATTERY_CELL_NIMH_AAA, 0.997));
        charger.setItem(3, cell(VoltcraftItems.BATTERY_21700_HIGH_DRAIN, 0.999));
        context.runAfterDelay(190, () -> {
            for (int i = 0; i < 4; i++) {
                context.assertTrue(BatteryCellItem.getCharge(charger.getItem(i)) == 1.0, "cell " + i + " is full, got "
                    + BatteryCellItem.getCharge(charger.getItem(i)));
                context.assertTrue(charger.getLamp(i) == BatteryChargerBlockEntity.Lamp.FULL, "green lamp " + i);
            }
            between(context, 0.0, 0.1, reading(charger).watts(), "nothing drawn for full cells");
            between(context, 0.05, 0.3, socket(context).outletBank().adapter(0).watts(), "the adapter idles");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testOnlyUsbCableJoinsChargerToAdapter(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context);
        fill(charger, VoltcraftItems.BATTERY_CELL_NIMH, 0.2);
        context.assertTrue("wrong_socket".equals(cable(context, PlugType.USB)), "no USB cable into 230 V");
        context.assertTrue("wrong_cord".equals(cable(context, PlugType.EURO)), "no mains cord into the charger");
        context.assertTrue(Plugs.putAdapter(context.getLevel(), socket(context), 0) == null, "the adapter goes in");
        context.assertTrue("occupied".equals(Plugs.putAdapter(context.getLevel(), socket(context), 0)), "but only one");
        context.runAfterDelay(40, () -> {
            between(context, 0.2, 0.2, BatteryCellItem.getCharge(charger.getItem(0)), "no charge without a cable");
            context.assertTrue(cable(context, PlugType.USB) == null, "the cable fits the adapter");
        });
        context.runAfterDelay(100, () -> {
            context.assertTrue(BatteryCellItem.getCharge(charger.getItem(0)) > 0.2, "charges");
            context.setBlock(new BlockPos(0, 1, 5), Blocks.AIR);
        });
        double[] left = new double[1];
        context.runAfterDelay(120, () -> left[0] = BatteryCellItem.getCharge(charger.getItem(0)));
        context.runAfterDelay(160, () -> {
            between(context, left[0], left[0], BatteryCellItem.getCharge(charger.getItem(0)), "dead mains charge nothing");
            context.assertTrue(charger.getLamp(0) == BatteryChargerBlockEntity.Lamp.OFF, "lamp off");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testAdapterStaysInSocketAndDropsWithIt(GameTestHelper context) {
        plugged(context);
        var registries = context.getLevel().registryAccess();
        OutletBlockEntity copy = new OutletBlockEntity(socket(context).getBlockPos(), socket(context).getBlockState());
        copy.loadWithComponents(socket(context).saveWithoutMetadata(registries), registries);
        context.assertTrue(copy.outletBank().adapter(0) != null && context.absolutePos(CHARGER).equals(copy.plug(0)), "survives a restart");
        context.destroyBlock(SOCKET);
        context.runAfterDelay(5, () -> {
            context.assertItemEntityCountIs(VoltcraftItems.ADAPTER_USB, SOCKET, 3.0, 1);
            context.assertItemEntityCountIs(VoltcraftItems.CORD_USB, SOCKET, 3.0, 1);
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testChargerWindowTakesOnlyRechargeableCells(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context);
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
