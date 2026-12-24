package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBenchBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.item.tool.BatteryBay;
import com.ostapyrih.voltcraft.item.tool.ClampMeterItem;
import com.ostapyrih.voltcraft.item.tool.InstrumentItem;
import com.ostapyrih.voltcraft.item.tool.ThermalImage;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Clamp meter, oscilloscope, thermal camera, pliers, fuse cartridges and the battery bench. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class InstrumentGameTests {
    private static void near(GameTestHelper context, double expected, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= 0.03 * Math.abs(expected) + 0.005,
            what + ": expected " + expected + ", got " + actual);
    }

    private static Player player(GameTestHelper context, BlockPos beside, ItemStack held) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atCenterOf(context.absolutePos(beside)));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    private static boolean clamp(GameTestHelper context, Player player, BlockPos pos) {
        BlockPos at = context.absolutePos(pos);
        return ClampMeterItem.clamp(context.getLevel(), player, at, Vec3.atBottomCenterOf(at));
    }

    private static ScopeReading scope(GameTestHelper context, BlockPos pos, Direction side) {
        BlockPos at = context.absolutePos(pos);
        return ScopeReading.at(GridManager.get(context.getLevel()), context.getLevel(), at, Vec3.atCenterOf(at), side);
    }

    private static void click(GameTestHelper context, Player player, BlockPos pos) {
        BlockPos at = context.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        ItemStack held = player.getMainHandItem();
        if (!context.getBlockState(pos).useItemOn(held, context.getLevel(), player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
            context.getBlockState(pos).useWithoutItem(context.getLevel(), player, hit);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testClampRemembersTheHighestCurrent(GameTestHelper context) {
        MultimeterGameTests.circuit(context, 48.0, 0.0, 10.0);
        BlockPos wire = MultimeterGameTests.PLUS_WIRE;
        Player player = player(context, wire.above(), new ItemStack(VoltcraftItems.CLAMP_METER));
        var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(MultimeterGameTests.LOAD));
        context.startSequence().thenIdle(10).thenExecute(() -> {
            context.assertTrue(clamp(context, player, wire), "it closes around a bare wire");
            near(context, 4.8, ClampMeterItem.sample(context.getLevel(), player)[0], "amps");
            load.setTargetValue(5.0);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 9.6, ClampMeterItem.sample(context.getLevel(), player)[0], "amps at half the resistance");
            load.setTargetValue(20.0);
        }).thenIdle(10).thenExecute(() -> {
            double[] amps = ClampMeterItem.sample(context.getLevel(), player);
            near(context, 2.4, amps[0], "amps afterwards");
            near(context, 9.6, amps[1], "highest amps");
            player.moveTo(player.position().add(20.0, 0.0, 0.0));
            context.assertTrue(ClampMeterItem.sample(context.getLevel(), player) == null, "it comes off when the player leaves");
        }).thenSucceed();
    }

    /** Both conductors of a mains cable cancel out. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testClampReadsNothingAroundAMainsCable(GameTestHelper context) {
        EarthingGameTests.circuit(context, VoltcraftBlocks.CIRCUIT_BREAKER);
        Player player = player(context, EarthingGameTests.EARTH_WIRE.above(), new ItemStack(VoltcraftItems.CLAMP_METER));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            context.assertTrue(clamp(context, player, EarthingGameTests.SOURCE.south()), "around the mains cable");
            near(context, 0.0, ClampMeterItem.sample(context.getLevel(), player)[0], "mains cable");
        }).thenSucceed();
    }

    /** An earth wire carries what a fault sends into the ground. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testClampFindsAFaultInTheEarthWire(GameTestHelper context) {
        double ohms = ShockGameTests.faultThroughSoil(context, VoltcraftBlocks.CIRCUIT_BREAKER);
        Player player = player(context, ShockGameTests.FAULT_WIRE.above(), new ItemStack(VoltcraftItems.CLAMP_METER));
        context.startSequence().thenIdle(30).thenExecute(() -> {
            context.assertTrue(clamp(context, player, ShockGameTests.FAULT_WIRE), "around the earth wire");
            double amps = ClampMeterItem.sample(context.getLevel(), player)[0];
            context.assertTrue(Math.abs(amps - 230.0 / ohms) < 0.05 * amps, "230 V through " + ohms + " ohm, got " + amps);
            context.assertTrue(clamp(context, player, ShockGameTests.ROD.north()), "around the source's earth wire");
            double back = ClampMeterItem.sample(context.getLevel(), player)[0];
            context.assertTrue(Math.abs(back - amps) < 0.05 * amps, "the same comes back at the source, got " + back);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testOscilloscopeReadsWiresAndDevices(GameTestHelper context) {
        EarthingGameTests.circuit(context, VoltcraftBlocks.CIRCUIT_BREAKER);
        context.runAfterDelay(20, () -> {
            ScopeReading cable = scope(context, EarthingGameTests.SOURCE.south(), Direction.UP);
            context.assertTrue(cable != null && cable.volts().size() == 1, "one line in the cable");
            near(context, 230.0, cable.volts().getFirst().magnitude(), "volts in the cable");
            near(context, 50.0, cable.frequencyHz(), "frequency");
            ScopeReading lamp = scope(context, EarthingGameTests.LAMP, Direction.UP);
            near(context, 0.26, lamp.amps().magnitude(), "amps of the lamp");
            near(context, 0.0, lamp.lag(), "a lamp does not shift the current");
            context.assertTrue(scope(context, new BlockPos(0, 4, 0), Direction.UP) == null, "nothing in the air");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public void testThermalImageShowsTheHotWire(GameTestHelper context) {
        MultimeterGameTests.circuit(context, 48.0, 0.0, 2.0);
        context.runAfterDelay(200, () -> {
            BlockPos wire = context.absolutePos(MultimeterGameTests.PLUS_WIRE);
            ThermalImage image = ThermalImage.take(context.getLevel(), wire);
            double known = GridManager.get(context.getLevel()).readingAt(wire).temperatureC();
            double seen = image.spots().stream().filter(spot -> spot.pos().equals(wire)).findFirst().orElseThrow().celsius();
            near(context, known, seen, "temperature of the wire");
            context.assertTrue(seen > image.airC() + 2.0, "a wire at 24 A is warmer than the air, got " + seen);
            context.assertTrue(image.color(image.airC()) != image.color((float) seen), "and has another colour");
            context.assertTrue(image.spots().stream().noneMatch(spot -> Float.isNaN(spot.celsius())), "no unknown temperatures");
            context.succeed();
        });
    }

    /** A cut end stays cut when a neighbour changes, until the pliers join it. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public void testPliersCutAndJoin(GameTestHelper context) {
        MultimeterGameTests.circuit(context, 48.0, 0.0, 10.0);
        // One thin wire bridges a gap in the plus line.
        for (int x = 1; x <= 6; x++) {
            context.setBlock(new BlockPos(x, 1, 4), Blocks.AIR);
            context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(new BlockPos(x, 1, 4)), Direction.DOWN,
                ConductorType.INSULATED_COPPER, WireColor.RED, true), "room for a wire");
        }
        var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(MultimeterGameTests.LOAD));
        BlockPos end = new BlockPos(6, 1, 4);
        BlockPos middle = new BlockPos(3, 1, 4);
        context.startSequence().thenIdle(15).thenExecute(() -> {
            near(context, 4.8, load.getLastDeliveredCurrent(), "amps through the wire");
            turn(context, end, Direction.NORTH, WireLaying.Turned.CUT);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, load.getLastDeliveredCurrent(), "amps after the cut at the terminal");
            context.setBlock(end.above(), Blocks.STONE);
            context.setBlock(end.above(), Blocks.AIR);
            context.getLevel().updateNeighborsAt(context.absolutePos(MultimeterGameTests.LOAD), Blocks.STONE);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, load.getLastDeliveredCurrent(), "a cut end does not join by itself");
            turn(context, end, Direction.NORTH, WireLaying.Turned.JOINED);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 4.8, load.getLastDeliveredCurrent(), "amps after joining");
            turn(context, middle, Direction.SOUTH, WireLaying.Turned.NO_FREE_END);
            turn(context, middle, Direction.EAST, WireLaying.Turned.CUT);
            turn(context, middle, Direction.SOUTH, WireLaying.Turned.NOTHING_THERE);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, load.getLastDeliveredCurrent(), "amps after the cut in the middle");
            turn(context, middle, Direction.EAST, WireLaying.Turned.JOINED);
        }).thenIdle(10).thenExecute(() -> near(context, 4.8, load.getLastDeliveredCurrent(), "amps again")).thenSucceed();
    }

    private static void turn(GameTestHelper context, BlockPos pos, Direction side, WireLaying.Turned expected) {
        BlockPos at = context.absolutePos(pos);
        WireRun run = ((WiringBlockEntity) context.getLevel().getBlockEntity(at)).run(Direction.DOWN, WireColor.RED.ordinal());
        double lane = WireColor.RED.lane() / 16.0;
        Vec3 hit = Vec3.atLowerCornerOf(at).add(lane, 0.05, lane).relative(side, 0.2);
        context.assertTrue(WireLaying.sideAt(run, at, hit) == side, "a click towards " + side + " means that end");
        WireLaying.Turned turned = WireLaying.turnEnd(context.getLevel(), at, run, side);
        context.assertTrue(turned == expected, "pliers towards " + side + ": expected " + expected + ", got " + turned);
    }

    /** 20 A: a 10 A cartridge burns, a 32 A one holds; pulled out, nothing flows. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testFuseCartridges(GameTestHelper context) {
        SwitchgearProtectionGameTests.build(context, SwitchgearProtectionGameTests.Device.FUSE, 2.4);
        BlockPos box = SwitchgearProtectionGameTests.PROTECTION_POS;
        Player player = player(context, box.above(), new ItemStack(VoltcraftItems.FUSE_CARTRIDGE_10A, 2));
        context.startSequence().thenIdle(10).thenExecute(() -> {
            click(context, player, box);
            context.assertTrue(player.getMainHandItem().getCount() == 1, "one cartridge is used");
            context.assertTrue(player.getInventory().countItem(VoltcraftItems.FUSE_CARTRIDGE_32A) == 1, "the good one comes back");
        }).thenIdle(50).thenExecute(() -> {
            context.assertTrue(context.getBlockState(box).getValue(FuseBoxBlock.BLOWN), "10 A burns at 20 A");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoltcraftItems.FUSE_CARTRIDGE_32A));
            click(context, player, box);
            context.assertTrue(player.getInventory().countItem(VoltcraftItems.FUSE_CARTRIDGE_10A) == 0, "a burnt one does not");
        }).thenIdle(60).thenExecute(() -> {
            context.assertFalse(context.getBlockState(box).getValue(FuseBoxBlock.BLOWN), "32 A holds");
            near(context, 20.0, SwitchgearProtectionGameTests.load(context).getLastDeliveredCurrent(), "amps through 32 A");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(context, player, box);
            context.assertTrue(player.getInventory().countItem(VoltcraftItems.FUSE_CARTRIDGE_32A) >= 1, "pulled out by hand");
        }).thenIdle(10).thenExecute(() ->
            near(context, 0.0, SwitchgearProtectionGameTests.load(context).getLastDeliveredCurrent(), "amps without a fuse")).thenSucceed();
    }

    /** The bench on a wall socket charges the NiMH cells inside a multimeter, and leaves alkaline ones alone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testBenchChargesCellsInsideATool(GameTestHelper context) {
        MultimeterGameTests.circuit(context, 0.0, 0.0, 10.0);
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 1, 7, 2, 7)) {
            context.setBlock(pos, pos.getZ() == 7 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
        EarthingGameTests.source(context, new BlockPos(0, 1, 5));
        EarthingGameTests.mains(context, new BlockPos(0, 1, 6), Direction.DOWN);
        EarthingGameTests.mains(context, new BlockPos(0, 1, 6), Direction.SOUTH);
        EarthingGameTests.mains(context, new BlockPos(1, 1, 6), Direction.SOUTH);
        BlockPos socket = new BlockPos(2, 1, 6);
        context.setBlock(socket, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        BlockPos pos = new BlockPos(2, 1, 4);
        context.setBlock(pos, VoltcraftBlocks.BATTERY_BENCH);
        BatteryBenchBlockEntity bench = (BatteryBenchBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        bench.setItem(0, MultimeterGameTests.meter(VoltcraftItems.BATTERY_CELL_NIMH, 2, 0.2));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 0.2, charge(bench), "charge without a plug");
            String problem = TestCords.plugIn(context.getLevel(), (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(socket)),
                0, context.absolutePos(pos));
            context.assertTrue(problem == null, "plug: " + problem);
        }).thenIdle(100).thenExecute(() -> {
            context.assertTrue(bench.isPowered(), "powered from the socket");
            context.assertTrue(charge(bench) > 0.21 && bench.getAmps() > 0.5, "NiMH in the tool charges, got " + charge(bench));
            double watts = bench.getElectricalDevice().input().reading().watts();
            context.assertTrue(watts > BatteryBenchBlockEntity.IDLE_WATTS + 1.0 && watts < 12.0, "from a few watts, got " + watts);
            bench.setItem(0, MultimeterGameTests.meter(VoltcraftItems.BATTERY_CELL_ALKALINE, 2, 0.5));
        }).thenIdle(40).thenExecute(() -> {
            near(context, 0.5, charge(bench), "alkaline cells are not charged");
            near(context, 0.0, bench.getAmps(), "amps into alkaline cells");
        }).thenSucceed();
    }

    private static double charge(BatteryBenchBlockEntity bench) {
        return BatteryCellItem.getCharge(BatteryBenchBlockEntity.cellsOf(bench.getItem(0)).getFirst());
    }

    /** Each tool takes cells of its own size only and stops when they are gone. */
    @GameTest(template = "empty")
    public void testToolsRunOnTheirOwnCells(GameTestHelper context) {
        Item[][] pairs = {{VoltcraftItems.CLAMP_METER, VoltcraftItems.BATTERY_CELL_ALKALINE_AAA},
            {VoltcraftItems.OSCILLOSCOPE_TABLET, VoltcraftItems.BATTERY_18650_LI_ION},
            {VoltcraftItems.THERMAL_IMAGING_CAMERA, VoltcraftItems.BATTERY_18650_LI_ION}};
        for (Item[] pair : pairs) {
            ItemStack tool = new ItemStack(pair[0]);
            InstrumentItem item = (InstrumentItem) pair[0];
            Player player = player(context, new BlockPos(1, 1, 1), tool);
            context.assertFalse(item.run(player, tool, 20), "no cells, no reading: " + pair[0]);
            player.getAbilities().instabuild = true;
            context.assertFalse(item.run(player, tool, 20), "nor in creative mode: " + pair[0]);
            context.assertFalse(BatteryBay.accepts(item.batteryBay(), new ItemStack(VoltcraftItems.BATTERY_CELL_ALKALINE),
                BatteryBay.cells(tool)), "AA does not fit " + pair[0]);
            var cells = BatteryBay.cells(tool);
            for (int i = 0; i < cells.size(); i++) {
                cells.set(i, new ItemStack(pair[1]));
                BatteryCellItem.setCharge(cells.get(i), 0.9);
            }
            BatteryBay.setCells(tool, cells);
            context.assertTrue(item.run(player, tool, 200), "runs on its cells: " + pair[0]);
            context.assertTrue(BatteryCellItem.getCharge(BatteryBay.cells(tool).getFirst()) < 0.9, "and drains them: " + pair[0]);
        }
        context.succeed();
    }
}
