package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.LightSwitchBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.PanelBlock;
import com.ostapyrih.voltcraft.block.wiring.PanelBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Thin wires, mains cable, fixtures on the wall, plugs and extension leads. What a player does with a wire in hand is in {@link WireLeadingGameTests}. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class WiringGameTests {
    private static final Direction N = Direction.NORTH;
    private static final Direction S = Direction.SOUTH;
    private static final Direction E = Direction.EAST;
    private static final Direction DOWN = Direction.DOWN;

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    /** A floor, and a wall at z = 7. */
    private static void room(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                for (int y = 0; y < 5; y++) {
                    context.setBlock(at(x, y, z), y == 0 || z == 7 ? Blocks.SMOOTH_STONE : Blocks.AIR);
                }
            }
        }
    }

    private static <T extends BlockEntity> T entity(GameTestHelper context, BlockPos pos, Class<T> type) {
        return type.cast(context.getLevel().getBlockEntity(context.absolutePos(pos)));
    }

    private static void source(GameTestHelper context, BlockPos pos, double volts, double hz) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState().setValue(CreativeGeneratorBlock.FACING, N));
        var source = entity(context, pos, CreativeGeneratorBlockEntity.class);
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(0.001);
        source.setEnabled(true);
    }

    private static CreativeLoadBlockEntity load(GameTestHelper context, BlockPos pos, double ohms) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState().setValue(CreativeLoadBlock.FACING, N));
        var load = entity(context, pos, CreativeLoadBlockEntity.class);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(ohms);
        load.setEnabled(true);
        return load;
    }

    private static ApplianceBlockEntity place(GameTestHelper context, BlockPos pos, Appliance kind, Direction facing) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, facing));
        return entity(context, pos, ApplianceBlockEntity.class);
    }

    private static double watts(ApplianceBlockEntity device) {
        return device.getElectricalDevice().input().reading().watts();
    }

    private static void near(GameTestHelper context, double expected, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= 0.03 * Math.abs(expected) + 0.01,
            what + ": expected " + expected + ", got " + actual);
    }

    /** Lays a wire behind {@code face} of {@code pos}: without a player it joins what is around, a sneaking player begins a new one. */
    private static boolean lay(GameTestHelper context, ItemStack wire, BlockPos pos, Direction face, boolean sneak) {
        Player player = null;
        if (sneak) {
            player = context.makeMockPlayer(GameType.SURVIVAL);
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, wire);
        }
        BlockPos wall = context.absolutePos(pos.relative(face));
        return wire.useOn(new UseOnContext(context.getLevel(), player, InteractionHand.MAIN_HAND, wire, new BlockHitResult(
            Vec3.atCenterOf(wall).relative(face.getOpposite(), 0.5), face.getOpposite(), wall, false))).consumesAction();
    }

    private static ItemStack wire(WireColor color) {
        ItemStack stack = ((WireItem) VoltcraftItems.CABLE_COPPER_INSULATED).of(color);
        stack.setCount(64);
        return stack;
    }

    private static ItemStack mains() {
        return new ItemStack(VoltcraftItems.CABLE_MAINS, 64);
    }

    private static void line(GameTestHelper context, ItemStack wire, Direction face, BlockPos... path) {
        for (BlockPos pos : path) {
            context.assertTrue(lay(context, wire, pos, face, false), "No room for a wire at " + pos);
        }
    }

    private static WireRun run(GameTestHelper context, BlockPos pos, Direction face, int lane) {
        WiringBlockEntity wiring = entity(context, pos, WiringBlockEntity.class);
        return wiring == null ? null : wiring.run(face, lane);
    }

    private static void fixture(GameTestHelper context, Block block, BlockPos pos, Direction facing) {
        context.setBlock(pos, block.defaultBlockState().setValue(FixtureBlock.FACING, facing));
    }

    private static void plug(GameTestHelper context, BlockPos socket, int outlet, BlockPos device, String expected) {
        String result = Plugs.plugIn(context.getLevel(), entity(context, socket, OutletBlockEntity.class), outlet, context.absolutePos(device));
        context.assertTrue(java.util.Objects.equals(expected, result), "Plugging in " + device + ": expected " + expected + ", got " + result);
    }

    /** Plus and minus go through the same five block spaces side by side. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testPlusAndMinusShareABlock(GameTestHelper context) {
        room(context);
        source(context, at(1, 1, 3), 48.0, 0.0);
        CreativeLoadBlockEntity load = load(context, at(5, 1, 3), 10.0);
        line(context, wire(WireColor.RED), DOWN, at(1, 1, 4), at(1, 1, 5), at(2, 1, 5), at(3, 1, 5), at(4, 1, 5), at(5, 1, 5), at(5, 1, 4));
        line(context, wire(WireColor.BLACK), DOWN, at(1, 1, 2), at(0, 1, 2), at(0, 1, 3), at(0, 1, 4), at(0, 1, 5), at(1, 1, 5),
            at(2, 1, 5), at(3, 1, 5), at(4, 1, 5), at(5, 1, 5), at(6, 1, 5), at(6, 1, 4), at(6, 1, 3), at(6, 1, 2), at(5, 1, 2));
        BlockPos middle = at(3, 1, 5);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 4.8, load.getLastDeliveredCurrent(), "amps through both wires");
            WireLaying.remove(context.getLevel(), context.absolutePos(middle), run(context, middle, DOWN, WireColor.RED.ordinal()), false);
            context.assertTrue(run(context, middle, DOWN, WireColor.BLACK.ordinal()) != null, "Taking the red wire must leave the black one");
        }).thenIdle(10).thenExecute(() -> {
            near(context, 0.0, load.getLastDeliveredCurrent(), "amps without the red wire");
            line(context, wire(WireColor.RED), DOWN, middle);
        }).thenIdle(20).thenExecute(() ->
            near(context, 4.8, load.getLastDeliveredCurrent(), "amps after the repair")).thenSucceed();
    }

    /** Along the floor, up a block, over its top and down the other side; and it falls off when the block goes. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testWireClimbsOverABlock(GameTestHelper context) {
        room(context);
        source(context, at(1, 1, 3), 48.0, 0.0);
        CreativeLoadBlockEntity load = load(context, at(5, 1, 3), 10.0);
        BlockPos hump = at(3, 1, 4);
        context.setBlock(hump, Blocks.STONE);
        for (int x = 1; x <= 5; x++) {
            context.setBlock(at(x, 1, 2), VoltcraftBlocks.CABLE_COPPER_BARE);
        }
        ItemStack red = wire(WireColor.RED);
        line(context, red, DOWN, at(1, 1, 4), at(2, 1, 4));
        line(context, red, E, at(2, 1, 4));
        line(context, red, DOWN, at(3, 2, 4));
        line(context, red, Direction.WEST, at(4, 1, 4));
        line(context, red, DOWN, at(4, 1, 4), at(5, 1, 4));
        context.assertTrue(red.getCount() == 57, "Seven wires laid, left " + red.getCount());
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 4.8, load.getLastDeliveredCurrent(), "amps over the block");
            context.setBlock(hump, Blocks.AIR);
            context.assertTrue(context.getBlockState(at(3, 2, 4)).isAir(), "The wire on top must fall");
            context.assertTrue(run(context, at(2, 1, 4), E, WireColor.RED.ordinal()) == null, "The wire on the side must fall");
            context.assertTrue(run(context, at(2, 1, 4), DOWN, WireColor.RED.ordinal()).hasLooseEnd(), "The wire on the floor stays, cut");
            context.assertItemEntityPresent(VoltcraftItems.CABLE_COPPER_INSULATED, at(3, 2, 4), 3.0);
        }).thenIdle(10).thenExecute(() ->
            near(context, 0.0, load.getLastDeliveredCurrent(), "amps without the block")).thenSucceed();
    }

    /** A wire of the wrong colour, or one laid while sneaking, stays unconnected; by hand any wire goes on a terminal. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testWiresJoinOnlyWhereTheyShould(GameTestHelper context) {
        room(context);
        source(context, at(3, 1, 3), 48.0, 0.0);
        line(context, wire(WireColor.BLUE), DOWN, at(3, 1, 4));
        context.assertTrue(run(context, at(3, 1, 4), DOWN, WireColor.BLUE.ordinal()).ends().isEmpty(), "Blue must not take the plus terminal");
        line(context, wire(WireColor.GREY), N, at(3, 1, 4));
        context.assertTrue(!run(context, at(3, 1, 4), N, WireColor.GREY.ordinal()).ends().isEmpty(), "Laid right onto the terminal it must join");
        line(context, wire(WireColor.RED), DOWN, at(1, 1, 1));
        line(context, wire(WireColor.BLACK), DOWN, at(2, 1, 1));
        context.assertTrue(run(context, at(1, 1, 1), DOWN, WireColor.RED.ordinal()).ends().isEmpty(), "Red must not join black");
        lay(context, wire(WireColor.RED), at(0, 1, 1), DOWN, true);
        context.assertTrue(run(context, at(1, 1, 1), DOWN, WireColor.RED.ordinal()).ends().isEmpty(), "Sneaking must not join");
        context.assertTrue(!lay(context, mains(), at(1, 1, 1), DOWN, false), "No room for a mains cable on a wire");
        context.succeed();
    }

    /**
     * Generator, mains cable up the wall, panel. First group: a socket and a kettle. Second group: a wall switch
     * and a lamp. Seen from the room the first group is on the left, which is east here.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public void testHouse(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos panel = at(2, 2, 6);
        BlockPos socket = at(4, 2, 6);
        BlockPos lightSwitch = at(3, 1, 6);
        fixture(context, VoltcraftBlocks.DISTRIBUTION_PANEL, panel, N);
        fixture(context, VoltcraftBlocks.SOCKET_SINGLE, socket, N);
        fixture(context, VoltcraftBlocks.LIGHT_SWITCH, lightSwitch, N);
        ApplianceBlockEntity kettle = place(context, at(4, 1, 4), Appliance.KETTLE, N);
        ApplianceBlockEntity lamp = place(context, at(5, 1, 6), Appliance.LAMP, E);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(1, 3, 6), at(2, 3, 6), at(3, 2, 6), at(2, 1, 6), at(4, 1, 6));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 0.0, watts(kettle), "kettle not plugged in");
            near(context, 0.0, watts(lamp), "lamp switched off");
            plug(context, socket, 0, at(4, 1, 4), null);
            context.setBlock(lightSwitch, context.getBlockState(lightSwitch).setValue(LightSwitchBlock.ON, true));
        }).thenIdle(20).thenExecute(() -> {
            near(context, 1980.0, watts(kettle), "kettle in the socket");
            near(context, 60.0, watts(lamp), "lamp switched on");
            near(context, 8.9, entity(context, panel, PanelBlockEntity.class).amps(0), "amps through the main breaker");
            GridManager grid = GridManager.get(context.getLevel());
            BlockPos cable = context.absolutePos(at(1, 3, 6));
            near(context, 230.0, CircuitProbe.wire(grid, CircuitProbe.probe(grid, context.getLevel(), cable, null)).volts(), "volts in the cable");
            context.setBlock(panel, context.getBlockState(panel).setValue(PanelBlock.BREAKERS.get(1), false));
        }).thenIdle(20).thenExecute(() -> {
            near(context, 0.0, watts(kettle), "kettle with its group off");
            near(context, 60.0, watts(lamp), "lamp on the other group");
            context.setBlock(panel, context.getBlockState(panel).setValue(PanelBlock.BREAKERS.get(0), false));
        }).thenIdle(20).thenExecute(() ->
            near(context, 0.0, watts(lamp), "lamp with the main breaker off")).thenSucceed();
    }

    /** Four kettles on one group: its 16 A breaker trips and the rest of the house stays on. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public void testOverloadTripsOnlyItsGroup(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        BlockPos panel = at(2, 2, 6);
        fixture(context, VoltcraftBlocks.DISTRIBUTION_PANEL, panel, N);
        fixture(context, VoltcraftBlocks.SOCKET_DOUBLE, at(4, 2, 6), N);
        fixture(context, VoltcraftBlocks.SOCKET_DOUBLE, at(6, 2, 6), N);
        ApplianceBlockEntity lamp = place(context, at(3, 1, 6), Appliance.LAMP, E);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6), at(0, 2, 6), at(0, 3, 6), at(1, 3, 6), at(2, 3, 6), at(3, 2, 6), at(5, 2, 6), at(2, 1, 6));
        for (int i = 0; i < 4; i++) {
            BlockPos kettle = at(4 + i % 3, 1, 4 + i / 3);
            place(context, kettle, Appliance.KETTLE, N);
            plug(context, at(i < 2 ? 4 : 6, 2, 6), i % 2, kettle, null);
        }
        context.startSequence().thenIdle(400).thenExecute(() -> {
            context.assertTrue(!context.getBlockState(panel).getValue(PanelBlock.BREAKERS.get(1)), "35 A must trip the 16 A group");
            context.assertTrue(context.getBlockState(panel).getValue(PanelBlock.BREAKERS.get(0)), "The main breaker must hold");
            near(context, 60.0, watts(lamp), "lamp on the other group");
        }).thenSucceed();
    }

    /** A mains cable goes through a breaker as one: the breaker opens the live and the neutral goes past. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testMainsCableThroughABreaker(GameTestHelper context) {
        room(context);
        source(context, at(3, 1, 1), 230.0, 50.0);
        BlockPos breaker = at(3, 1, 3);
        context.setBlock(breaker, VoltcraftBlocks.CIRCUIT_BREAKER.defaultBlockState().setValue(CircuitBreakerBlock.FACING, N));
        ApplianceBlockEntity lamp = place(context, at(3, 1, 5), Appliance.LAMP, S);
        line(context, mains(), DOWN, at(3, 1, 2), at(3, 1, 4));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 60.0, watts(lamp), "lamp behind the breaker");
            entity(context, breaker, CircuitBreakerBlockEntity.class).setTripped(true);
        }).thenIdle(20).thenExecute(() -> near(context, 0.0, watts(lamp), "lamp with the breaker open")).thenSucceed();
    }

    /** In a junction box a mains cable splits into brown and blue, and wires of one colour branch. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testJunctionBoxSplitsTheCable(GameTestHelper context) {
        room(context);
        source(context, at(1, 1, 1), 230.0, 50.0);
        fixture(context, VoltcraftBlocks.JUNCTION_BOX, at(1, 1, 4), Direction.UP);
        ApplianceBlockEntity first = place(context, at(3, 1, 4), Appliance.LAMP, S);
        ApplianceBlockEntity second = place(context, at(5, 1, 4), Appliance.LAMP, S);
        line(context, mains(), DOWN, at(1, 1, 2), at(1, 1, 3));
        // Lamps have the live terminal north, the neutral one south.
        line(context, wire(WireColor.BROWN), DOWN, at(2, 1, 4), at(2, 1, 3), at(3, 1, 3));
        line(context, wire(WireColor.BLUE), DOWN, at(1, 1, 5), at(2, 1, 5), at(3, 1, 5));
        line(context, wire(WireColor.BROWN), DOWN, at(0, 1, 4), at(0, 1, 3), at(0, 1, 2), at(0, 1, 1), at(0, 1, 0), at(1, 1, 0),
            at(2, 1, 0), at(3, 1, 0), at(4, 1, 0), at(5, 1, 0), at(5, 1, 1), at(5, 1, 2), at(5, 1, 3));
        line(context, wire(WireColor.BLUE), DOWN, at(0, 1, 4), at(0, 1, 5), at(0, 1, 6), at(1, 1, 6), at(2, 1, 6), at(3, 1, 6),
            at(4, 1, 6), at(5, 1, 6), at(5, 1, 5));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            near(context, 60.0, watts(first), "first lamp");
            near(context, 60.0, watts(second), "second lamp");
        }).thenSucceed();
    }

    /** Reach of a cord, a plug whose device is gone, and what the game remembers. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testPlugsAndSavedWires(GameTestHelper context) {
        room(context);
        BlockPos socket = at(1, 2, 6);
        BlockPos kettle = at(1, 1, 5);
        fixture(context, VoltcraftBlocks.SOCKET_DOUBLE, socket, N);
        place(context, kettle, Appliance.KETTLE, N);
        place(context, at(6, 1, 5), Appliance.KETTLE, N);
        place(context, at(2, 1, 5), Appliance.LAMP, N);
        plug(context, socket, 0, at(6, 1, 5), "too_far");
        plug(context, socket, 0, at(2, 1, 5), "none");
        plug(context, socket, 0, kettle, null);
        plug(context, socket, 1, kettle, null);
        var outlet = entity(context, socket, OutletBlockEntity.class);
        context.assertTrue(outlet.plug(0) == null && outlet.plug(1) != null, "A device has one plug");
        var registries = context.getLevel().registryAccess();
        var loaded = new OutletBlockEntity(outlet.getBlockPos(), outlet.getBlockState());
        loaded.loadWithComponents(outlet.saveWithoutMetadata(registries), registries);
        context.assertTrue(outlet.plug(1).equals(loaded.plug(1)), "The plug must be saved");
        line(context, wire(WireColor.RED), DOWN, at(4, 1, 1), at(5, 1, 1), at(5, 1, 2));
        var wiring = entity(context, at(5, 1, 1), WiringBlockEntity.class);
        var copy = new WiringBlockEntity(wiring.getBlockPos(), wiring.getBlockState());
        copy.loadWithComponents(wiring.saveWithoutMetadata(registries), registries);
        context.assertTrue(wiring.runs().getFirst().ends().size() == 2 && copy.runs().equals(wiring.runs()), "Wires must be saved: " + copy.runs());
        context.setBlock(kettle, Blocks.AIR);
        context.startSequence().thenIdle(5).thenExecute(() ->
            context.assertTrue(outlet.plug(1) == null, "The plug of a removed device must be out")).thenSucceed();
    }

    /** With clicks alone: sneak and click the kettle with an empty hand, then click the socket; click it again to pull the plug. */
    @SuppressWarnings("removal")
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testPlugIsMovedByClicks(GameTestHelper context) {
        room(context);
        BlockPos socket = at(3, 1, 6);
        BlockPos kettle = at(3, 1, 4);
        fixture(context, VoltcraftBlocks.SOCKET_SINGLE, socket, N);
        place(context, kettle, Appliance.KETTLE, N);
        var player = context.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(context.absolutePos(at(2, 1, 5))));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        click(context, player, kettle);
        player.setShiftKeyDown(false);
        var outlet = entity(context, socket, OutletBlockEntity.class);
        click(context, player, socket);
        context.assertTrue(context.absolutePos(kettle).equals(outlet.plug(0)), "Clicks must plug the kettle in, got " + outlet.plug(0));
        click(context, player, socket);
        context.assertTrue(outlet.plug(0) == null, "A click on the plug must pull it out");
        player.discard();
        context.getLevel().getServer().getPlayerList().remove(player);
        context.succeed();
    }

    private static void click(GameTestHelper context, net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        BlockPos target = context.absolutePos(pos);
        player.gameMode.useItemOn(player, context.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(target), N, target, false));
    }

    /** An extension lead feeds what fits and burns under three kettles, 26 A. */
    @GameTest(template = "empty", timeoutTicks = 1600)
    public void testExtensionLeadBurnsWhenOverloaded(GameTestHelper context) {
        room(context);
        source(context, at(0, 1, 5), 230.0, 50.0);
        fixture(context, VoltcraftBlocks.SOCKET_SINGLE, at(1, 1, 6), N);
        line(context, mains(), DOWN, at(0, 1, 6));
        line(context, mains(), S, at(0, 1, 6));
        BlockPos lead = at(4, 1, 3);
        fixture(context, VoltcraftBlocks.EXTENSION_LEAD_5, lead, Direction.UP);
        plug(context, at(1, 1, 6), 0, lead, null);
        ApplianceBlockEntity kettle = place(context, at(4, 1, 1), Appliance.KETTLE, N);
        plug(context, lead, 0, at(4, 1, 1), null);
        context.startSequence().thenIdle(100).thenExecute(() -> {
            near(context, 1970.0, watts(kettle), "one kettle on the lead");
            for (int i = 1; i <= 2; i++) {
                place(context, at(4 + i, 1, 1), Appliance.KETTLE, N);
                plug(context, lead, i, at(4 + i, 1, 1), null);
            }
        }).thenWaitUntil(() -> context.assertBlockNotPresent(VoltcraftBlocks.EXTENSION_LEAD_5, lead)).thenExecute(() ->
            context.assertTrue(entity(context, at(1, 1, 6), OutletBlockEntity.class).plug(0) == null, "Its plug must be out")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public void testPowerInletTurnsWithTheBlock(GameTestHelper context) {
        // The kettle's inlet is at (8, 2, 16) of its model: low in the middle of the back.
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            context.setBlock(at(3, 1, 3), ExampleMod.APPLIANCES.get(Appliance.KETTLE).get().defaultBlockState().setValue(ApplianceBlock.FACING, facing));
            DeviceAdapter adapter = (DeviceAdapter) GridDevices.of(context.getLevel().getBlockEntity(context.absolutePos(at(3, 1, 3))));
            Vec3 back = Vec3.atLowerCornerOf(facing.getOpposite().getNormal());
            context.assertTrue(adapter.inlet().side() == facing.getOpposite(), "the plug sticks out of the back");
            context.assertTrue(adapter.inlet().point().distanceTo(new Vec3(0.5, 0.125, 0.5).add(back.scale(0.5))) < 1e-6,
                "inlet facing " + facing + " at " + adapter.inlet().point());
            context.setBlock(at(3, 1, 3), Blocks.AIR);
        }
        context.succeed();
    }
}
