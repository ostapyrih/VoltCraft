package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.example.appliances.ExampleMod;
import com.example.appliances.PhoneItem;
import com.ostapyrih.voltcraft.block.generation.FoldingPanelBlockEntity;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlock;
import com.ostapyrih.voltcraft.block.portable.PortablePowerBlockEntity;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.item.PowerBankItem;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;

/** Folding solar panels and power banks: what they give, and that they give no more than they took. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class PortablePowerGameTests {
    private static final BlockPos HERE = new BlockPos(2, 1, 4);
    private static final BlockPos THERE = new BlockPos(4, 1, 4);

    static void floor(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
            }
        }
    }

    static FoldingPanelBlockEntity panel(GameTestHelper context, BlockPos pos, Block block) {
        context.getLevel().setDayTime(6000L);
        BlockPos at = context.absolutePos(pos);
        for (int y = at.getY() + 1; y <= 320; y++) {
            context.getLevel().setBlock(at.atY(y), Blocks.AIR.defaultBlockState(), 2);
        }
        context.setBlock(pos, block);
        return (FoldingPanelBlockEntity) context.getLevel().getBlockEntity(at);
    }

    static PortablePowerBlockEntity power(GameTestHelper context, BlockPos pos, PortablePowerBlock block, double charge) {
        context.setBlock(pos, block);
        PortablePowerBlockEntity power = (PortablePowerBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        power.battery().set(charge, 1.0, GridConstants.AMBIENT_C);
        return power;
    }

    static ApplianceBlockEntity put(GameTestHelper context, BlockPos pos, Appliance kind) {
        return LowVoltageGameTests.put(context, pos, kind, Direction.NORTH);
    }

    static PortReading reading(ApplianceBlockEntity device) {
        return device.getElectricalDevice().input().reading();
    }

    static void join(GameTestHelper context, OutletHost from, PlugType type, BlockPos device) {
        join(context, from, type, device, type);
    }

    static void join(GameTestHelper context, OutletHost from, PlugType type, BlockPos device, PlugType cord) {
        for (int i = 0; i < from.outletBank().size(); i++) {
            if (from.outletType(i) == type && from.outletBank().plug(i) == null) {
                String problem = Plugs.plugIn(context.getLevel(), from, i, context.absolutePos(device), cord);
                context.assertTrue(problem == null, "cord " + cord + ": " + problem);
                return;
            }
        }
        context.fail("no free outlet for " + type);
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 120)
    public void testFoldingPanelLightsALamp(GameTestHelper context) {
        floor(context);
        FoldingPanelBlockEntity panel = panel(context, HERE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_50);
        ApplianceBlockEntity lamp = put(context, THERE, Appliance.USB_LAMP);
        join(context, panel, PlugType.USB, THERE);
        context.runAfterDelay(80, () -> {
            BatteryChargerGameTests.between(context, 30.0, 50.0, panel.peakWatts(), "watts of the sun");
            BatteryChargerGameTests.between(context, 4.7, 5.1, reading(lamp).volts(), "volts at the lamp");
            BatteryChargerGameTests.between(context, 4.9, 5.1, reading(lamp).watts(), "watts of the lamp");
            context.succeed();
        });
    }

    /** A cord that was pulled out is gone on the clients too, also when its device was broken. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 60)
    public void testClientsSeeThatACordIsGone(GameTestHelper context) {
        floor(context);
        FoldingPanelBlockEntity panel = panel(context, HERE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_50);
        put(context, THERE, Appliance.USB_LAMP);
        join(context, panel, PlugType.USB, THERE);
        var registries = context.getLevel().registryAccess();
        var seen = new FoldingPanelBlockEntity(panel.getBlockPos(), panel.getBlockState());
        seen.loadWithComponents(panel.getUpdateTag(registries), registries);
        context.assertTrue(context.absolutePos(THERE).equals(seen.outletBank().plug(0)), "the client sees the cord");
        context.setBlock(THERE, Blocks.AIR);
        context.runAfterDelay(5, () -> {
            context.assertTrue(panel.outletBank().plug(0) == null, "the cord fell out");
            context.assertFalse(panel.getUpdateTag(registries).isEmpty(), "clients throw an empty tag away");
            seen.loadWithComponents(panel.getUpdateTag(registries), registries);
            context.assertTrue(seen.outletBank().plug(0) == null, "the client sees that it is gone");
            context.succeed();
        });
    }

    /** Two devices that want far more than the sun gives share what there is, without flickering. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 420)
    public void testWeakPanelChargesSlowly(GameTestHelper context) {
        floor(context);
        FoldingPanelBlockEntity panel = panel(context, HERE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_25);
        BlockPos other = new BlockPos(2, 1, 6);
        ApplianceBlockEntity[] heaters = {put(context, THERE, Appliance.USB_HEATER), put(context, other, Appliance.USB_HEATER)};
        join(context, panel, PlugType.USB, THERE);
        join(context, panel, PlugType.USB, other);
        double[] sum = new double[1];
        int[] dark = new int[1];
        for (int t = 100; t < 400; t++) {
            context.runAfterDelay(t, () -> {
                for (ApplianceBlockEntity heater : heaters) {
                    sum[0] += reading(heater).watts() / 300.0;
                    dark[0] += heater.getElectricalDevice().input().isPowered() ? 0 : 1;
                }
            });
        }
        context.runAfterDelay(400, () -> {
            BatteryChargerGameTests.between(context, 0.55 * panel.peakWatts(), 0.9 * panel.peakWatts(), sum[0], "average watts");
            context.assertTrue(dark[0] == 0, "they went off for " + dark[0] + " ticks");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 60)
    public void testSmallestPanelHasNoLead(GameTestHelper context) {
        floor(context);
        context.assertTrue(panel(context, HERE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_25).plugType() == null, "25 W");
        context.assertTrue(panel(context, THERE, VoltcraftBlocks.SOLAR_PANEL_FOLDING_100).plugType() == PlugType.SOLAR, "100 W");
        context.succeed();
    }

    /** The charge that went in equals what the cable brought, less the loss of the charger. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testPowerBankChargesFromUsbC(GameTestHelper context) {
        BatteryChargerGameTests.charger(context);
        PortablePowerBlockEntity bank = power(context, HERE, VoltcraftBlocks.POWER_BANK_74, 0.3);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        context.assertTrue(Plugs.putAdapter(context.getLevel(), socket, 0, PowerAdapter.Kind.USB_C) == null, "adapter");
        context.assertTrue(Plugs.plugIn(context.getLevel(), socket, 0, context.absolutePos(HERE), PlugType.USB_C) == null, "cable");
        double[] before = new double[1];
        double[] taken = new double[1];
        context.runAfterDelay(80, () -> before[0] = bank.battery().wattHours());
        for (int t = 80; t < 240; t++) {
            context.runAfterDelay(t, () -> taken[0] += bank.getElectricalDevice().input().reading().watts() * GridConstants.DT);
        }
        context.runAfterDelay(240, () -> {
            BatteryChargerGameTests.between(context, 18.5, 20.1, bank.getElectricalDevice().input().reading().volts(), "volts");
            BatteryChargerGameTests.between(context, 40.0, 66.0, bank.wattsIn(), "watts");
            double stored = (bank.battery().wattHours() - before[0]) * 3600.0 / GridConstants.STORAGE_TIME_SCALE;
            BatteryChargerGameTests.between(context, 0.80, 0.93, stored / taken[0], "part of the energy that was stored");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public void testPowerBankRunsDevices(GameTestHelper context) {
        floor(context);
        PortablePowerBlockEntity bank = power(context, HERE, VoltcraftBlocks.POWER_BANK_74, 0.8);
        ApplianceBlockEntity lamp = put(context, THERE, Appliance.USB_LAMP);
        BlockPos desk = new BlockPos(2, 1, 6);
        ApplianceBlockEntity laptop = put(context, desk, Appliance.USB_LAPTOP);
        join(context, bank, PlugType.USB, THERE);
        join(context, bank, PlugType.USB_C, desk);
        double[] before = new double[1];
        context.runAfterDelay(80, () -> {
            BatteryChargerGameTests.between(context, 4.7, 5.1, reading(lamp).volts(), "volts of USB");
            BatteryChargerGameTests.between(context, 18.5, 20.1, reading(laptop).volts(), "volts of USB-C");
            before[0] = bank.battery().wattHours();
        });
        context.runAfterDelay(240, () -> {
            BatteryChargerGameTests.between(context, 64.0, 67.0, bank.wattsOut(), "watts out");
            double used = (before[0] - bank.battery().wattHours()) * 3600.0 / GridConstants.STORAGE_TIME_SCALE;
            double given = 65.0 * 160.0 * GridConstants.DT;
            BatteryChargerGameTests.between(context, 0.78, 0.93, given / used, "part of the energy that came out");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testEmptyPowerBankIsOff(GameTestHelper context) {
        floor(context);
        PortablePowerBlockEntity bank = power(context, HERE, VoltcraftBlocks.POWER_BANK_37, 0.0);
        ApplianceBlockEntity lamp = put(context, THERE, Appliance.USB_LAMP);
        join(context, bank, PlugType.USB, THERE);
        context.assertTrue("itself".equals(Plugs.plugIn(context.getLevel(), bank, 1, context.absolutePos(HERE), PlugType.USB_C)), "it powers itself");
        context.runAfterDelay(80, () -> {
            BatteryChargerGameTests.between(context, 0.0, 0.01, reading(lamp).volts(), "volts of an empty bank");
            BatteryChargerGameTests.between(context, 0.0, 0.0, bank.battery().charge(), "charge");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testPowerBankKeepsItsChargeInTheHand(GameTestHelper context) {
        floor(context);
        PortablePowerBlockEntity bank = power(context, HERE, VoltcraftBlocks.POWER_BANK_37, 0.0);
        bank.battery().set(0.42, 0.9, 25.0);
        ItemStack stack = Block.getDrops(bank.getBlockState(), context.getLevel(), bank.getBlockPos(), bank).getFirst();
        BatteryChargerGameTests.between(context, 0.42, 0.42, stack.getOrDefault(VoltcraftDataComponents.BATTERY_CHARGE, 0.0), "charge");
        BatteryChargerGameTests.between(context, 0.9, 0.9, stack.getOrDefault(VoltcraftDataComponents.BATTERY_HEALTH, 0.0), "health");
        context.succeed();
    }

    /** 5 W-hours for a phone cost the bank a little more than that, and only while it is on. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testPowerBankChargesAPhoneInThePocket(GameTestHelper context) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        PhoneItem phone = ExampleMod.PHONE.get();
        ItemStack handset = new ItemStack(phone);
        handset.set(VoltcraftDataComponents.BATTERY_CHARGE, 0.5);
        ItemStack bank = new ItemStack(VoltcraftItems.POWER_BANK_37);
        PowerBankItem item = (PowerBankItem) VoltcraftItems.POWER_BANK_37;
        bank.set(VoltcraftDataComponents.BATTERY_CHARGE, 0.5);
        player.getInventory().setItem(0, bank);
        player.getInventory().setItem(1, handset);
        for (int i = 0; i < 400; i++) {
            item.inventoryTick(bank, context.getLevel(), player, 0, false);
        }
        BatteryChargerGameTests.between(context, 0.5, 0.5, phone.batteryCharge(handset), "phone beside a bank that is off");
        PowerBankItem.setOn(bank, true);
        // Every call counts for a second only at the whole seconds of the world.
        int[] calls = new int[1];
        for (int t = 1; t <= 41; t++) {
            context.runAfterDelay(t, () -> {
                calls[0] += context.getLevel().getGameTime() % 20 == 0 ? 1 : 0;
                item.inventoryTick(bank, context.getLevel(), player, 0, false);
            });
        }
        context.runAfterDelay(45, () -> {
            double got = (phone.batteryCharge(handset) - 0.5) * 4.5 * 3.7;
            double gave = (0.5 - item.batteryCharge(bank)) * 37.0;
            BatteryChargerGameTests.between(context, 0.03 * calls[0], 20.0 * 24.0 / 3600.0 * calls[0], got, "Wh for the phone");
            BatteryChargerGameTests.between(context, 0.70, 0.90, got / gave, "part that arrived");
            context.succeed();
        });
    }
}
