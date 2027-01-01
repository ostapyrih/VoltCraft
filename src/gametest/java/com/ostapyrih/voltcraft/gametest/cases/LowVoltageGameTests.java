package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.api.device.PortStatus;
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

/** Adapters for 12 and 24 V, USB-C, USB sockets for the wall and the thin cable of two cores. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class LowVoltageGameTests {
    private static final BlockPos DEVICE = new BlockPos(2, 1, 4);

    static ApplianceBlockEntity put(GameTestHelper context, BlockPos pos, Appliance kind, Direction facing) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, facing));
        return (ApplianceBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static PortReading reading(ApplianceBlockEntity device) {
        return device.getElectricalDevice().input().reading();
    }

    private static String cord(GameTestHelper context, OutletBlockEntity socket, int outlet, BlockPos device, PlugType type) {
        return Plugs.plugIn(context.getLevel(), socket, outlet, context.absolutePos(device), type);
    }

    private static void joined(GameTestHelper context, String problem) {
        context.assertTrue(problem == null, "cord: " + problem);
    }

    private static void refused(GameTestHelper context, String expected, String actual) {
        context.assertTrue(expected.equals(actual), "expected " + expected + ", got " + actual);
    }

    /** A live 230 V socket with an adapter in it, and nothing else. */
    private static PowerAdapter adapter(GameTestHelper context, PowerAdapter.Kind kind) {
        BatteryChargerGameTests.charger(context);
        context.setBlock(DEVICE, Blocks.AIR);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        joined(context, Plugs.putAdapter(context.getLevel(), socket, 0, kind));
        return socket.outletBank().adapter(0);
    }

    private static boolean cable(GameTestHelper context, ConductorType type, BlockPos pos) {
        return WireLaying.lay(context.getLevel(), context.absolutePos(pos), Direction.DOWN, type, null, true);
    }

    private static void thin(GameTestHelper context, int... xz) {
        for (int i = 0; i < xz.length; i += 2) {
            context.assertTrue(cable(context, ConductorType.LOW_VOLTAGE_CABLE, new BlockPos(xz[i], 1, xz[i + 1])), "no room at " + xz[i] + ", " + xz[i + 1]);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testRouterOnTheRoundPlug(GameTestHelper context) {
        PowerAdapter adapter = adapter(context, PowerAdapter.Kind.DC_12);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        ApplianceBlockEntity router = put(context, DEVICE, Appliance.ROUTER, Direction.NORTH);
        refused(context, "wrong_cord", cord(context, socket, 0, DEVICE, PlugType.USB));
        BlockPos other = new BlockPos(3, 1, 4);
        put(context, other, Appliance.USB_LAMP, Direction.NORTH);
        refused(context, "wrong_socket", cord(context, socket, 0, other, PlugType.USB));
        joined(context, cord(context, socket, 0, DEVICE, PlugType.DC));
        context.assertTrue(!Plugs.isWrongVoltage(context.getLevel(), socket, 0), "12 V are right for the router");
        context.runAfterDelay(80, () -> {
            BatteryChargerGameTests.between(context, 11.7, 12.0, reading(router).volts(), "volts at the router");
            BatteryChargerGameTests.between(context, 7.9, 8.1, reading(router).watts(), "watts of the router");
            BatteryChargerGameTests.between(context, 9.0, 10.0, adapter.watts(), "watts from the mains");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testAdapterOf24Volts(GameTestHelper context) {
        adapter(context, PowerAdapter.Kind.DC_24);
        ApplianceBlockEntity iron = put(context, DEVICE, Appliance.SOLDERING_STATION, Direction.NORTH);
        joined(context, cord(context, BatteryChargerGameTests.socket(context), 0, DEVICE, PlugType.DC));
        context.runAfterDelay(80, () -> {
            BatteryChargerGameTests.between(context, 23.5, 24.0, reading(iron).volts(), "volts");
            context.succeed();
        });
    }

    /** The round plug fits all six, so a wrong one is the player's fault: too little does not start it, too much trips it. */
    private static void wrong(GameTestHelper context, PowerAdapter.Kind kind, PortStatus expected) {
        adapter(context, kind);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        ApplianceBlockEntity router = put(context, DEVICE, Appliance.ROUTER, Direction.NORTH);
        joined(context, cord(context, socket, 0, DEVICE, PlugType.DC));
        context.assertTrue(Plugs.isWrongVoltage(context.getLevel(), socket, 0), "the player is not warned");
        context.runAfterDelay(80, () -> {
            context.assertTrue(reading(router).status() == expected, "status " + reading(router).status());
            BatteryChargerGameTests.between(context, 0.0, 0.01, reading(router).watts(), "watts of the router");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testNineVoltsAreTooLittleForTheRouter(GameTestHelper context) {
        wrong(context, PowerAdapter.Kind.DC_9, PortStatus.BROWNOUT);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testTwentyFourVoltsTripTheRouter(GameTestHelper context) {
        wrong(context, PowerAdapter.Kind.DC_24, PortStatus.SURGE);
    }

    /** Each adapter gives its voltage at its 2 A, through a cord that holds them. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public void testEveryAdapterGivesTwoAmps(GameTestHelper context) {
        PowerAdapter.Kind[] kinds = {PowerAdapter.Kind.DC_9, PowerAdapter.Kind.DC_12, PowerAdapter.Kind.DC_16,
            PowerAdapter.Kind.DC_18, PowerAdapter.Kind.DC_21, PowerAdapter.Kind.DC_24};
        BatteryChargerGameTests.charger(context);
        ApplianceBlockEntity load = put(context, DEVICE, Appliance.DC_TESTER, Direction.NORTH);
        for (int i = 0; i < kinds.length; i++) {
            PowerAdapter.Kind kind = kinds[i];
            context.runAfterDelay(1 + 100L * i, () -> {
                context.destroyBlock(BatteryChargerGameTests.SOCKET);
                context.setBlock(BatteryChargerGameTests.SOCKET, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
                OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
                joined(context, Plugs.putAdapter(context.getLevel(), socket, 0, kind));
                joined(context, cord(context, socket, 0, DEVICE, PlugType.DC));
            });
            context.runAfterDelay(90 + 100L * i, () -> {
                BatteryChargerGameTests.between(context, 1.85, 2.0, reading(load).amps(), "amps from " + kind);
                BatteryChargerGameTests.between(context, 0.93 * kind.volts(), kind.volts(), reading(load).volts(), "volts from " + kind);
            });
        }
        context.runAfterDelay(100L * kinds.length, context::succeed);
    }

    /** Nothing without a device, 20 V for a laptop, 5 V from a simple adapter. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public void testUsbCGivesWhatTheDeviceAsksFor(GameTestHelper context) {
        PowerAdapter charger = adapter(context, PowerAdapter.Kind.USB_C);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        ApplianceBlockEntity[] laptop = new ApplianceBlockEntity[1];
        context.runAfterDelay(60, () -> {
            BatteryChargerGameTests.between(context, 0.0, 0.01, charger.outputVolts(), "volts without a device");
            BatteryChargerGameTests.between(context, 0.1, 0.4, charger.watts(), "idle watts");
            laptop[0] = put(context, DEVICE, Appliance.USB_LAPTOP, Direction.NORTH);
            refused(context, "wrong_socket", cord(context, socket, 0, DEVICE, PlugType.USB));
            joined(context, cord(context, socket, 0, DEVICE, PlugType.USB_C));
        });
        context.runAfterDelay(140, () -> {
            BatteryChargerGameTests.between(context, 18.9, 20.0, reading(laptop[0]).volts(), "volts from USB-C");
            BatteryChargerGameTests.between(context, 59.0, 61.0, reading(laptop[0]).watts(), "watts from USB-C");
            context.destroyBlock(BatteryChargerGameTests.SOCKET);
            context.setBlock(BatteryChargerGameTests.SOCKET, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
            OutletBlockEntity again = BatteryChargerGameTests.socket(context);
            joined(context, Plugs.putAdapter(context.getLevel(), again, 0, PowerAdapter.Kind.USB));
            joined(context, cord(context, again, 0, DEVICE, PlugType.USB));
        });
        context.runAfterDelay(260, () -> {
            BatteryChargerGameTests.between(context, 4.4, 5.1, reading(laptop[0]).volts(), "volts from USB");
            BatteryChargerGameTests.between(context, 7.9, 8.1, reading(laptop[0]).watts(), "watts from USB");
            context.succeed();
        });
    }

    /** Two ports on one supply of 3 A, straight on the cable of 230 V. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testUsbSocketOfTheWall(GameTestHelper context) {
        BatteryChargerGameTests.charger(context);
        context.setBlock(BatteryChargerGameTests.SOCKET, VoltcraftBlocks.SOCKET_USB.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        BlockPos[] places = {DEVICE, new BlockPos(3, 1, 4)};
        ApplianceBlockEntity[] lamps = new ApplianceBlockEntity[2];
        refused(context, "wrong_adapter", Plugs.putAdapter(context.getLevel(), socket, 0, PowerAdapter.Kind.USB));
        for (int i = 0; i < 2; i++) {
            lamps[i] = put(context, places[i], Appliance.USB_LAMP, Direction.NORTH);
            joined(context, cord(context, socket, i, places[i], PlugType.USB));
        }
        double[] most = new double[1];
        PowerAdapter supply = socket.outletBank().builtIn();
        context.runAfterDelay(100, () -> {
            for (ApplianceBlockEntity lamp : lamps) {
                BatteryChargerGameTests.between(context, 4.7, 5.1, reading(lamp).volts(), "volts at a lamp");
            }
            BatteryChargerGameTests.between(context, 11.5, 13.0, supply.watts(), "watts from the mains");
            for (int i = 0; i < 2; i++) {
                put(context, places[i], Appliance.USB_HEATER, Direction.NORTH);
            }
        });
        for (int t = 120; t < 220; t++) {
            context.runAfterDelay(t, () -> most[0] = Math.max(most[0], supply.outputAmps()));
        }
        context.runAfterDelay(220, () -> {
            BatteryChargerGameTests.between(context, 2.0, 3.05, most[0], "amps of both ports under overload");
            context.succeed();
        });
    }

    /** From a battery of 12 or 24 V over the thin cable; nothing from 5 V. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public void testUsbSocketOnABattery(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
            }
        }
        BlockPos socketPos = new BlockPos(4, 1, 2);
        BlockPos lampPos = new BlockPos(4, 1, 4);
        ApplianceBlockEntity battery = put(context, new BlockPos(2, 1, 1), Appliance.DC_GENERATOR, Direction.NORTH);
        battery.outputVolts = 12.0;
        context.setBlock(socketPos, VoltcraftBlocks.SOCKET_USB_DC.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        thin(context, 2, 2, 3, 2);
        ApplianceBlockEntity lamp = put(context, lampPos, Appliance.USB_LAMP, Direction.NORTH);
        OutletBlockEntity socket = (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(socketPos));
        joined(context, cord(context, socket, 1, lampPos, PlugType.USB));
        double[] volts = {12.0, 24.0};
        for (int i = 0; i < 2; i++) {
            double now = volts[i];
            context.runAfterDelay(70 * i + 1, () -> battery.outputVolts = now);
            context.runAfterDelay(70 * i + 65, () -> {
                BatteryChargerGameTests.between(context, 4.8, 5.1, reading(lamp).volts(), "volts of USB from " + now + " V");
                BatteryChargerGameTests.between(context, 5.4, 6.0, socket.outletBank().builtIn().watts(), "watts from " + now + " V");
            });
        }
        context.runAfterDelay(150, () -> battery.outputVolts = 5.0);
        context.runAfterDelay(220, () -> {
            BatteryChargerGameTests.between(context, 0.0, 0.1, reading(lamp).volts(), "volts from a flat battery");
            context.succeed();
        });
    }

    /** 24 W over ten blocks: 11% lost at 12 V, 3% at 24 V. */
    private static void strip(GameTestHelper context, PowerAdapter.Kind kind, Appliance strip, double amps) {
        PowerAdapter adapter = adapter(context, kind);
        BlockPos terminal = new BlockPos(3, 1, 4);
        context.setBlock(terminal, VoltcraftBlocks.DC_TERMINAL.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        joined(context, cord(context, BatteryChargerGameTests.socket(context), 0, terminal, kind.plug()));
        ApplianceBlockEntity end = put(context, new BlockPos(2, 1, 2), strip, Direction.EAST);
        thin(context, 4, 4, 5, 4, 6, 4, 7, 4, 7, 3, 7, 2, 6, 2, 5, 2, 4, 2, 3, 2);
        context.runAfterDelay(80, () -> {
            double cord = 2.0 * ConductorType.cordOf(kind.plug()).getBaseResistance() * 3.0 * amps;
            double drop = 2.0 * 0.034 * 10.0 * amps;
            BatteryChargerGameTests.between(context, 0.97 * amps, 1.03 * amps, reading(end).amps(), "amps of the strip");
            BatteryChargerGameTests.between(context, 0.95 * drop, 1.05 * drop + 0.05,
                adapter.outputVolts() - reading(end).volts() - cord, "volts lost in ten blocks");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testThinCableLosesAtTwelveVolts(GameTestHelper context) {
        strip(context, PowerAdapter.Kind.DC_12, Appliance.STRIP_12, 2.0);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testThinCableHoldsAt24Volts(GameTestHelper context) {
        strip(context, PowerAdapter.Kind.DC_24, Appliance.STRIP_24, 1.0);
    }

    /** The thin cable stays off the mains, and the mains cable off low voltage. */
    @GameTest(template = "empty")
    public void testCablesKeepToTheirVoltage(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
            }
        }
        BlockPos[] places = {new BlockPos(1, 1, 1), new BlockPos(4, 1, 1), new BlockPos(1, 1, 5), new BlockPos(4, 1, 5)};
        context.setBlock(places[0], VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        context.setBlock(places[1], VoltcraftBlocks.SOCKET_USB.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        context.setBlock(places[2], VoltcraftBlocks.SOCKET_USB_DC.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        context.setBlock(places[3], VoltcraftBlocks.DC_TERMINAL.defaultBlockState().setValue(FixtureBlock.FACING, Direction.UP));
        for (int i = 0; i < 4; i++) {
            ConductorType[] types = {ConductorType.LOW_VOLTAGE_CABLE, ConductorType.MAINS_CABLE};
            Direction[] sides = {Direction.EAST, Direction.WEST};
            for (int k = 0; k < 2; k++) {
                BlockPos at = places[i].relative(sides[k]);
                context.assertTrue(cable(context, types[k], at), "no room");
                boolean leads = WireLaying.at(context.getLevel(), context.absolutePos(at)).runs().getFirst()
                    .goesTo(new WireEnd(sides[k].getOpposite(), WireEnd.Reach.BLOCK));
                context.assertTrue(leads == (i < 2 == (types[k] == ConductorType.MAINS_CABLE)), types[k] + " at " + i + " joined: " + leads);
            }
        }
        context.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testAdapterKeepsItsKind(GameTestHelper context) {
        adapter(context, PowerAdapter.Kind.DC_24);
        OutletBlockEntity socket = BatteryChargerGameTests.socket(context);
        var registries = context.getLevel().registryAccess();
        OutletBlockEntity copy = new OutletBlockEntity(socket.getBlockPos(), socket.getBlockState());
        copy.loadWithComponents(socket.saveWithoutMetadata(registries), registries);
        context.assertTrue(copy.outletBank().adapter(0).kind() == PowerAdapter.Kind.DC_24, "after a restart");
        context.destroyBlock(BatteryChargerGameTests.SOCKET);
        context.runAfterDelay(5, () -> {
            context.assertItemEntityCountIs(VoltcraftItems.ADAPTER_DC_24, BatteryChargerGameTests.SOCKET, 3.0, 1);
            context.succeed();
        });
    }
}
