package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.device.PowerAdapter;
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
    static final BlockPos SOCKET = new BlockPos(2, 1, 6);
    private static final BlockPos CHARGER = new BlockPos(2, 1, 4);

    /** A live socket and a charger beside it, not joined yet. */
    static BatteryChargerBlockEntity charger(GameTestHelper context) {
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

    static OutletBlockEntity socket(GameTestHelper context) {
        return (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(SOCKET));
    }

    private static String cable(GameTestHelper context, PlugType type) {
        return Plugs.plugIn(context.getLevel(), socket(context), 0, context.absolutePos(CHARGER), type);
    }

    private static BatteryChargerBlockEntity plugged(GameTestHelper context) {
        BatteryChargerBlockEntity charger = charger(context);
        context.assertTrue(Plugs.putAdapter(context.getLevel(), socket(context), 0, PowerAdapter.Kind.USB) == null, "the adapter goes in");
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

    static void between(GameTestHelper context, double low, double high, double actual, String what) {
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
            PowerAdapter adapter = socket(context).outletBank().adapter(0);
            between(context, 1.5, 2.0, adapter.outputAmps(), "amps from the adapter");
            between(context, 0.98, 1.02, adapter.watts() * PowerAdapter.Kind.USB.efficiency()
                / (adapter.outputVolts() * adapter.outputAmps() + PowerAdapter.Kind.USB.idleWatts() * PowerAdapter.Kind.USB.efficiency()), "energy from the mains");
            for (int i = 0; i < 4; i++) {
                between(context, 0.45, 0.56, charger.getBayAmps(i), "a quarter of the power in bay " + i);
                context.assertTrue(charger.getLamp(i) == BatteryChargerBlockEntity.Lamp.CHARGING, "red lamp " + i);
            }
            before[0] = BatteryCellItem.getCharge(charger.getItem(0));
        });
        context.runAfterDelay(180, () -> {
            // 5 s at 0.55 A into 3 Ah, 24 times faster than the clock.
            double most = 0.55 * 5.5 * 24 / 3600 / 3.0;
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

    /** The same 10 W give cells of 1.2 V more amps than cells of 3.7 V. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testChargerSharesPowerNotAmps(GameTestHelper context) {
        BatteryChargerBlockEntity charger = plugged(context);
        fill(charger, VoltcraftItems.BATTERY_CELL_NIMH, 0.2);
        context.runAfterDelay(80, () -> {
            for (int i = 0; i < 4; i++) {
                between(context, 1.2, 1.251, charger.getBayAmps(i), "half the capacity per hour in bay " + i);
            }
            between(context, 6.0, 8.0, reading(charger).watts(), "watts");
            between(context, 0.0, 2.0, socket(context).outletBank().adapter(0).outputAmps(), "amps from the adapter");
            // A large cell beside them: all are cut alike, and the adapter still gives no more than it can.
            charger.setItem(3, cell(VoltcraftItems.BATTERY_21700_HIGH_DRAIN, 0.3));
        });
        context.runAfterDelay(160, () -> {
            between(context, 0.3, 1.0, charger.getBayAmps(0), "amps into a small cell");
            between(context, 0.8, 1.6, charger.getBayAmps(3), "amps into the large cell");
            between(context, 7.0, 8.6, reading(charger).watts(), "watts");
            between(context, 1.5, 2.0, socket(context).outletBank().adapter(0).outputAmps(), "amps from the adapter");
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
        context.assertTrue(Plugs.putAdapter(context.getLevel(), socket(context), 0, PowerAdapter.Kind.USB) == null, "the adapter goes in");
        context.assertTrue("occupied".equals(Plugs.putAdapter(context.getLevel(), socket(context), 0, PowerAdapter.Kind.USB)), "but only one");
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

    private static ApplianceBlockEntity gadget(GameTestHelper context, Appliance kind) {
        context.setBlock(CHARGER, ExampleMod.APPLIANCES.get(kind).get());
        String problem = cable(context, PlugType.USB);
        context.assertTrue(problem == null, "cable: " + problem);
        return (ApplianceBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CHARGER));
    }

    /** Too much for the adapter: it never gives above 2 A, and works again with a lamp of 5 W. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testAdapterSurvivesOverload(GameTestHelper context) {
        charger(context);
        Plugs.putAdapter(context.getLevel(), socket(context), 0, PowerAdapter.Kind.USB);
        PowerAdapter adapter = socket(context).outletBank().adapter(0);
        gadget(context, Appliance.USB_HEATER);
        double[] most = new double[1];
        for (int t = 20; t < 100; t++) {
            context.runAfterDelay(t, () -> most[0] = Math.max(most[0], adapter.outputAmps()));
        }
        context.runAfterDelay(100, () -> {
            between(context, 0.0, 2.05, most[0], "amps under overload");
            context.assertTrue(adapter.watts() < 13.0, "no more than its rating from the mains, got " + adapter.watts());
            context.setBlock(CHARGER, Blocks.AIR);
        });
        ApplianceBlockEntity[] lamp = new ApplianceBlockEntity[1];
        context.runAfterDelay(110, () -> lamp[0] = gadget(context, Appliance.USB_LAMP));
        context.runAfterDelay(190, () -> {
            between(context, 4.8, 5.2, adapter.outputVolts(), "volts for the lamp");
            context.assertTrue(lamp[0].getElectricalDevice().input().isPowered(), "the lamp shines");
            context.succeed();
        });
    }

    /** A short in the gadget: the adapter switches off, tries again, and recovers. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testAdapterSwitchesOffOnAShort(GameTestHelper context) {
        charger(context);
        Plugs.putAdapter(context.getLevel(), socket(context), 0, PowerAdapter.Kind.USB);
        PowerAdapter adapter = socket(context).outletBank().adapter(0);
        gadget(context, Appliance.USB_SHORTED);
        int[] off = new int[1];
        for (int t = 20; t < 120; t++) {
            context.runAfterDelay(t, () -> off[0] += adapter.fault(0.0, 0.0) == DeviceFault.SHORT_CIRCUIT ? 1 : 0);
        }
        context.runAfterDelay(120, () -> {
            context.assertTrue(off[0] > 80, "off nearly all the time, was for " + off[0] + " of 100 ticks");
            context.setBlock(CHARGER, Blocks.AIR);
        });
        context.runAfterDelay(130, () -> gadget(context, Appliance.USB_LAMP));
        context.runAfterDelay(240, () -> {
            between(context, 4.8, 5.2, adapter.outputVolts(), "works again");
            context.succeed();
        });
    }

    /** The adapter also fits a generator and an extension lead behind it, with all its outlets full of them. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public void testAdapterInGeneratorAndExtensionLead(GameTestHelper context) {
        BlockPos generatorPos = new BlockPos(1, 1, 1);
        BlockPos leadPos = new BlockPos(3, 1, 3);
        BlockPos[] lamps = {new BlockPos(3, 1, 1), new BlockPos(5, 1, 3)};
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
            }
        }
        context.setBlock(generatorPos, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER);
        PortableGeneratorBlockEntity generator = (PortableGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(generatorPos));
        generator.addFuel(20000);
        generator.engine().start();
        context.setBlock(leadPos, VoltcraftBlocks.EXTENSION_LEAD_5.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        OutletBlockEntity lead = (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(leadPos));
        TestCords.plugIn(context.getLevel(), generator, 0, context.absolutePos(leadPos));
        OutletHost[] hosts = {generator, lead};
        for (int outlet = 0; outlet < lead.outletBank().size(); outlet++) {
            if (outlet != 1) {
                Plugs.putAdapter(context.getLevel(), lead, outlet, PowerAdapter.Kind.USB);
            }
        }
        for (int i = 0; i < 2; i++) {
            context.setBlock(lamps[i], ExampleMod.APPLIANCES.get(Appliance.USB_LAMP).get());
            context.assertTrue(Plugs.putAdapter(context.getLevel(), hosts[i], 1, PowerAdapter.Kind.USB) == null, "adapter " + i);
            String problem = Plugs.plugIn(context.getLevel(), hosts[i], 1, context.absolutePos(lamps[i]), PlugType.USB);
            context.assertTrue(problem == null, "cable " + i + ": " + problem);
        }
        context.runAfterDelay(280, () -> {
            for (int i = 0; i < 2; i++) {
                ApplianceBlockEntity lamp = (ApplianceBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(lamps[i]));
                between(context, 4.7, 5.2, lamp.getElectricalDevice().input().reading().volts(), "volts at lamp " + i
                    + ", generator on: " + generator.isActiveSource() + ", breaker open: " + generator.isBreakerOpen());
            }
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
