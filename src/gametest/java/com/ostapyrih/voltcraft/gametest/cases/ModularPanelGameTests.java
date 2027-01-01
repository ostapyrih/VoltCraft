package com.ostapyrih.voltcraft.gametest.cases;

import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.at;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.entity;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.fixture;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.line;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.load;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.mains;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.near;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.place;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.plug;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.room;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.source;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.watts;
import static com.ostapyrih.voltcraft.gametest.cases.WiringGameTests.wire;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlockEntity;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.ChangeoverSwitchBlock;
import com.ostapyrih.voltcraft.block.wiring.DimmerBlock;
import com.ostapyrih.voltcraft.block.wiring.DimmerBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.MeterSocketBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.ModularPanelBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.item.PanelModuleItem;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Panels with modules, and switches and sockets for comfort. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ModularPanelGameTests {
    private static final Direction N = Direction.NORTH;
    private static final Direction S = Direction.SOUTH;
    private static final Direction E = Direction.EAST;
    private static final Direction W = Direction.WEST;
    private static final Direction DOWN = Direction.DOWN;

    private static ModularPanelBlockEntity panel(GameTestHelper context, Block block, BlockPos pos, PanelModule main, PanelModule group) {
        fixture(context, block, pos, N);
        ModularPanelBlockEntity panel = entity(context, pos, ModularPanelBlockEntity.class);
        int columns = panel.panel().columns();
        panel.insert(0, main);
        for (int i = 0; i < ModularPanelBlock.GROUPS; i++) {
            panel.insert(columns + i * columns / ModularPanelBlock.GROUPS, group);
        }
        return panel;
    }

    private static void check(GameTestHelper context, boolean ok, String what) {
        context.assertTrue(ok, what);
    }

    /** A short circuit behind the third level opens only the breaker next to it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testShortCircuitOpensOnlyTheNearestOfThreeLevels(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        ModularPanelBlockEntity house = panel(context, VoltcraftBlocks.MODULAR_PANEL_12, at(2, 3, 6), PanelModule.C40, PanelModule.B25);
        ModularPanelBlockEntity floor = panel(context, VoltcraftBlocks.MODULAR_PANEL_6, at(4, 2, 6), PanelModule.B16, PanelModule.B6);
        ApplianceBlockEntity near = place(context, at(6, 2, 6), Appliance.LAMP, E);
        ApplianceBlockEntity far = place(context, at(3, 1, 6), Appliance.LAMP, E);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(0, 4, 6), at(1, 4, 6), at(2, 4, 6),
            at(3, 3, 6), at(4, 3, 6), at(5, 2, 6), at(2, 2, 6), at(2, 1, 6));
        CreativeLoadBlockEntity fault = load(context, at(4, 1, 4), 0.02);
        fault.setEnabled(false);
        line(context, wire(WireColor.BROWN), S, at(4, 1, 6));
        line(context, wire(WireColor.BROWN), DOWN, at(4, 1, 6), at(4, 1, 5));
        line(context, wire(WireColor.BLUE), S, at(4, 1, 6));
        line(context, wire(WireColor.BLUE), DOWN, at(4, 1, 6), at(5, 1, 6), at(5, 1, 5), at(5, 1, 4), at(5, 1, 3), at(4, 1, 3));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 60.0, watts(near), "lamp on the small panel");
            near(context, 60.0, watts(far), "lamp on the big panel");
            fault.setEnabled(true);
        }).thenIdle(20).thenExecute(() -> {
            check(context, floor.isTripped(4), "The breaker next to the fault must open");
            check(context, floor.isClosed(0) && floor.isClosed(3) && floor.isClosed(5), "The rest of the small panel must hold");
            check(context, house.isClosed(0) && house.isClosed(6) && house.isClosed(8) && house.isClosed(10), "The big panel must hold");
            near(context, 60.0, watts(near), "lamp beside the fault");
            near(context, 60.0, watts(far), "lamp in the other room");
        }).thenSucceed();
    }

    /** The relay opens at 150 V and at 280 V, and closes by itself when the voltage has been good for a while. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public void testVoltageRelay(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        var supply = entity(context, at(0, 1, 5), CreativeGeneratorBlockEntity.class);
        ModularPanelBlockEntity panel = panel(context, VoltcraftBlocks.MODULAR_PANEL_6, at(2, 2, 6), PanelModule.VOLTAGE_RELAY, PanelModule.B10);
        panel.insert(1, PanelModule.C32);
        panel.adjust(0, 2, -11);
        ApplianceBlockEntity lamp = place(context, at(3, 1, 6), Appliance.LAMP, E);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(1, 3, 6), at(2, 3, 6), at(2, 1, 6));
        context.startSequence().thenIdle(60).thenExecute(() -> {
            check(context, !panel.isClosed(0) && panel.secondsLeft(0) > 0, "It must wait before it closes");
            near(context, 0.0, watts(lamp), "lamp while the relay waits");
        }).thenIdle(70).thenExecute(() -> {
            near(context, 60.0, watts(lamp), "lamp at 230 V");
            supply.setVoltage(150.0);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, watts(lamp), "lamp at 150 V");
            supply.setVoltage(230.0);
        }).thenIdle(130).thenExecute(() -> {
            near(context, 60.0, watts(lamp), "lamp back at 230 V");
            supply.setVoltage(280.0);
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, watts(lamp), "lamp at 280 V");
            check(context, panel.isTripped(0) && panel.isClosed(1), "Only the relay opens");
            supply.setVoltage(230.0);
        }).thenIdle(130).thenExecute(() -> near(context, 60.0, watts(lamp), "the lamp lives")).thenSucceed();
    }

    /** A modular panel takes the place of the old one: its cables stay on, and so do the modules when a bigger one follows. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testReplacesThePanelOnTheWall(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos pos = at(2, 2, 6);
        fixture(context, VoltcraftBlocks.DISTRIBUTION_PANEL, pos, N);
        ApplianceBlockEntity lamp = place(context, at(3, 1, 6), Appliance.LAMP, E);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(1, 3, 6), at(2, 3, 6), at(2, 1, 6));
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 60.0, watts(lamp), "lamp on the old panel");
            click(context, player, new ItemStack(VoltcraftBlocks.MODULAR_PANEL_6), pos, 0.0, 0.0);
            check(context, context.getBlockState(pos).is(VoltcraftBlocks.MODULAR_PANEL_6), "The new panel must hang there");
            check(context, player.getInventory().contains(new ItemStack(VoltcraftBlocks.DISTRIBUTION_PANEL)), "The old panel comes back");
            click(context, player, new ItemStack(PanelModuleItem.of(PanelModule.C32)), pos, 0.0, 3.0);
            click(context, player, new ItemStack(PanelModuleItem.of(PanelModule.B10)), pos, 0.0, -3.0);
        }).thenIdle(20).thenExecute(() -> {
            near(context, 60.0, watts(lamp), "lamp on the new panel");
            click(context, player, new ItemStack(VoltcraftBlocks.MODULAR_PANEL_12), pos, 0.0, 0.0);
        }).thenIdle(20).thenExecute(() -> {
            check(context, context.getBlockState(pos).is(VoltcraftBlocks.MODULAR_PANEL_12), "The big panel must hang there");
            near(context, 60.0, watts(lamp), "lamp on the big panel, with the old modules");
        }).thenSucceed();
    }

    /** Clicks the front of a fixture that looks north. */
    private static void click(GameTestHelper context, Player player, ItemStack stack, BlockPos pos, double right, double up) {
        BlockPos target = context.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 hit = Vec3.atCenterOf(target).relative(FixtureBlock.right(N), right / 16.0).add(0.0, up / 16.0, 0.2);
        var state = context.getLevel().getBlockState(target);
        BlockHitResult at = new BlockHitResult(hit, N, target, false);
        state.useItemOn(stack, context.getLevel(), player, InteractionHand.MAIN_HAND, at);
    }

    private static void traveller(GameTestHelper context, BlockPos pos, WireColor color, WireColor west, WireColor east) {
        if (!context.getBlockState(pos).is(VoltcraftBlocks.WIRING)) {
            context.setBlock(pos, VoltcraftBlocks.WIRING);
        }
        entity(context, pos, WiringBlockEntity.class).put(new WireRun(ConductorType.INSULATED_COPPER, color, S,
            new WireEnd(W, WireEnd.Reach.BLOCK).to(west.ordinal()), new WireEnd(E, WireEnd.Reach.BLOCK).to(east.ordinal())));
    }

    /** Every one of three switches turns one load on and off, whatever the others do. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testOneLampFromThreeSwitches(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos first = at(1, 2, 6);
        BlockPos middle = at(3, 2, 6);
        BlockPos last = at(5, 2, 6);
        fixture(context, VoltcraftBlocks.SWITCH_TWO_WAY, first, N);
        fixture(context, VoltcraftBlocks.SWITCH_CROSSOVER, middle, N);
        fixture(context, VoltcraftBlocks.SWITCH_TWO_WAY, last, N);
        CreativeLoadBlockEntity lamp = load(context, at(5, 1, 4), 1000.0);
        line(context, wire(WireColor.BROWN), DOWN, at(0, 1, 6));
        line(context, wire(WireColor.BROWN), S, at(0, 1, 6), at(1, 1, 6), at(5, 1, 6));
        line(context, wire(WireColor.BROWN), DOWN, at(5, 1, 6), at(5, 1, 5));
        line(context, wire(WireColor.BLUE), DOWN, at(0, 1, 4), at(0, 1, 3), at(1, 1, 3), at(2, 1, 3), at(3, 1, 3), at(4, 1, 3), at(5, 1, 3));
        traveller(context, at(2, 2, 6), WireColor.BLACK, WireColor.BLACK, WireColor.BROWN);
        traveller(context, at(2, 2, 6), WireColor.GREY, WireColor.GREY, WireColor.BLACK);
        traveller(context, at(4, 2, 6), WireColor.BLACK, WireColor.GREY, WireColor.BLACK);
        traveller(context, at(4, 2, 6), WireColor.GREY, WireColor.BLUE, WireColor.GREY);
        boolean[] lit = new boolean[1];
        var sequence = context.startSequence().thenIdle(20).thenExecute(() -> lit[0] = lamp.getLastDeliveredCurrent() > 0.1);
        for (BlockPos pos : new BlockPos[]{first, middle, last, middle, first, last}) {
            sequence.thenExecute(() -> context.setBlock(pos, context.getBlockState(pos).cycle(ChangeoverSwitchBlock.ON))).thenIdle(10).thenExecute(() -> {
                double amps = lamp.getLastDeliveredCurrent();
                near(context, lit[0] ? 0.0 : 0.23, amps, "amps after the switch at " + pos);
                lit[0] = !lit[0];
            });
        }
        sequence.thenSucceed();
    }

    /** Half the power goes to the lamp, and off is off. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public void testDimmer(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos dimmer = at(2, 1, 6);
        fixture(context, VoltcraftBlocks.DIMMER, dimmer, N);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(1, 1, 6), at(3, 1, 6));
        ApplianceBlockEntity lamp = place(context, at(4, 1, 6), Appliance.LAMP, E);
        context.startSequence().thenExecute(() -> context.setBlock(dimmer, context.getBlockState(dimmer).setValue(DimmerBlock.ON, true)))
            .thenIdle(20).thenExecute(() -> {
                near(context, 60.0, watts(lamp), "lamp at full power");
                context.setBlock(dimmer, context.getBlockState(dimmer).setValue(DimmerBlock.LEVEL, 5));
            }).thenIdle(20).thenExecute(() -> {
                near(context, 30.0, entity(context, dimmer, DimmerBlockEntity.class).watts(), "watts through the dimmer at 50 %");
                near(context, 30.0, watts(lamp), "lamp at 50 %");
                context.setBlock(dimmer, context.getBlockState(dimmer).setValue(DimmerBlock.ON, false));
            }).thenIdle(20).thenExecute(() -> near(context, 0.0, watts(lamp), "lamp switched off")).thenSucceed();
    }

    /** The socket counts what its plug takes. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testMeteringSocket(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos socket = at(2, 1, 6);
        fixture(context, VoltcraftBlocks.SOCKET_METER, socket, N);
        ApplianceBlockEntity kettle = place(context, at(2, 1, 4), Appliance.KETTLE, N);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(1, 1, 6));
        plug(context, socket, 0, at(2, 1, 4), null);
        context.startSequence().thenIdle(40).thenExecute(() -> {
            MeterSocketBlockEntity meter = entity(context, socket, MeterSocketBlockEntity.class);
            near(context, 1980.0, watts(kettle), "kettle in the socket");
            near(context, 1980.0, meter.watts(), "watts on the socket");
            check(context, meter.wattHours() > 1.0, "It counts, got " + meter.wattHours());
        }).thenSucceed();
    }

    /** Beside water an ordinary socket and box leak, those for outdoors do not. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testOutdoorFixturesStayDry(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        Block[] blocks = {VoltcraftBlocks.SOCKET_SINGLE, VoltcraftBlocks.SOCKET_OUTDOOR, VoltcraftBlocks.JUNCTION_BOX_OUTDOOR};
        line(context, mains(), DOWN, at(0, 1, 6));
        for (int i = 0; i < blocks.length; i++) {
            fixture(context, blocks[i], at(2 + 2 * i, 2, 6), N);
        }
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(1, 2, 6), at(3, 2, 6), at(5, 2, 6));
        for (int i = 0; i < blocks.length; i++) {
            BlockPos above = at(2 + 2 * i, 3, 6);
            for (Direction side : new Direction[]{N, E, W}) {
                context.setBlock(above.relative(side), Blocks.SMOOTH_STONE);
            }
            context.setBlock(above, Blocks.WATER);
        }
        context.startSequence().thenIdle(60).thenExecute(() -> {
            for (int i = 0; i < blocks.length; i++) {
                check(context, context.getBlockState(at(2 + 2 * i, 2, 6)).is(blocks[i]), "Water must not wash away " + blocks[i]);
                boolean leaks = ShockHazard.caseFault(context.getLevel(), context.absolutePos(at(2 + 2 * i, 2, 6))) != null;
                check(context, leaks == (i == 0), blocks[i] + (leaks ? " leaks" : " does not leak"));
            }
        }).thenSucceed();
    }

    /** A cable that ends in the air is dangerous while it is live; and the meter tells which switch is open. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testLooseEndAndOpenSwitch(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos lightSwitch = at(3, 1, 6);
        fixture(context, VoltcraftBlocks.LIGHT_SWITCH, lightSwitch, N);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(1, 1, 6), at(2, 1, 6), at(4, 1, 6));
        context.setBlock(at(1, 2, 6), VoltcraftBlocks.WIRING);
        WiringBlockEntity below = entity(context, at(1, 1, 6), WiringBlockEntity.class);
        below.put(below.runs().getFirst().joined(new WireEnd(Direction.UP, WireEnd.Reach.FLAT)));
        entity(context, at(1, 2, 6), WiringBlockEntity.class).put(new WireRun(ConductorType.MAINS_CABLE, null, S, new WireEnd(DOWN, WireEnd.Reach.FLAT), null));
        ApplianceBlockEntity lamp = place(context, at(5, 1, 6), Appliance.LAMP, E);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            var level = context.getLevel();
            WireRun loose = entity(context, at(1, 2, 6), WiringBlockEntity.class).runs().getFirst();
            WireRun whole = entity(context, at(1, 1, 6), WiringBlockEntity.class).runs().getFirst();
            check(context, ShockHazard.touchLooseEnd(level, context.absolutePos(at(1, 2, 6)), loose, player), "A bare live end must hurt");
            check(context, !ShockHazard.touchLooseEnd(level, context.absolutePos(at(1, 1, 6)), whole, player), "A whole cable must not");
            player.setItemInHand(InteractionHand.MAIN_HAND, mains());
            check(context, !ShockHazard.touchLooseEnd(level, context.absolutePos(at(1, 2, 6)), loose, player), "Nor who is laying it");
            near(context, 0.0, watts(lamp), "lamp behind the open switch");
            BlockPos behind = context.absolutePos(at(4, 1, 6));
            WireRun run = entity(context, at(4, 1, 6), WiringBlockEntity.class).runs().getFirst();
            BlockPos found = CircuitProbe.openSwitch(GridManager.get(level), level, WireNodes.run(behind, run, WireColor.BROWN));
            check(context, context.absolutePos(lightSwitch).equals(found), "The open switch must be named, got " + found);
        }).thenSucceed();
    }
}
