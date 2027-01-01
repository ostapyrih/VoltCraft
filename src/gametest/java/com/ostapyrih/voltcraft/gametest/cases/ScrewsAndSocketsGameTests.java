package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.simulation.grid.DeviceTerminal;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Several screws on one face of a device, and the sockets in the front of inverters and generators. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ScrewsAndSocketsGameTests {
    private static final BlockPos DEVICE = new BlockPos(3, 1, 3);

    private static void clear(GameTestHelper context) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    private static void place(GameTestHelper context, BlockPos pos, Block block, Direction facing) {
        context.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    private static ApplianceBlockEntity appliance(GameTestHelper context, BlockPos pos, Appliance kind) {
        context.setBlock(pos, ExampleMod.APPLIANCES.get(kind).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.NORTH));
        return entity(context, pos);
    }

    private static void plug(GameTestHelper context, BlockPos host, int outlet, BlockPos device) {
        String problem = TestCords.plugIn(context.getLevel(), (OutletHost) entity(context, host), outlet, context.absolutePos(device));
        context.assertTrue(problem == null, "plug goes in, got " + problem);
    }

    private static double watts(ApplianceBlockEntity device) {
        return device.getElectricalDevice().input().reading().watts();
    }

    private static void near(GameTestHelper context, double expected, double tolerance, double actual, String what) {
        context.assertTrue(Math.abs(actual - expected) <= tolerance, what + ": expected " + expected + ", got " + actual);
    }

    private static CreativeGeneratorBlockEntity source(GameTestHelper context, BlockPos pos, double volts) {
        place(context, pos, VoltcraftBlocks.CREATIVE_GENERATOR, Direction.NORTH);
        CreativeGeneratorBlockEntity source = entity(context, pos);
        source.setVoltage(volts);
        source.setFrequency(0.0);
        source.setInternalResistance(0.001);
        source.setMaxCurrent(500.0);
        source.setEnabled(true);
        return source;
    }

    /** Device at (3,1,3) looking south, its input screws at (3,1,2); 48 V supply at (1,1,3), minus at (2,1,2), plus led round to (4,1,2). */
    private static void feed(GameTestHelper context) {
        source(context, new BlockPos(1, 1, 3), 48.0);
        for (int[] p : new int[][]{{1, 2}, {2, 2}, {1, 4}, {1, 5}, {2, 5}, {3, 5}, {4, 5}, {5, 5},
            {5, 4}, {5, 3}, {5, 2}, {4, 2}}) {
            context.setBlock(new BlockPos(p[0], 1, p[1]), VoltcraftGameTestMod.bareCable);
        }
        TestWires.lead(context, DEVICE, 1, new BlockPos(3, 1, 2), new BlockPos(2, 1, 2));
        TestWires.lead(context, DEVICE, 0, new BlockPos(3, 1, 2), new BlockPos(4, 1, 2));
    }

    /** A whole cable touches both screws at once and shorts the input; thin wires take one each. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testWholeCableShortsAnInput(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.CONVERTER_DC, Direction.SOUTH);
        feed(context);
        context.setBlock(new BlockPos(3, 1, 2), VoltcraftGameTestMod.bareCable);
        AbstractPowerConverterBlockEntity buck = entity(context, DEVICE);
        context.runAfterDelay(4, () -> {
            context.assertTrue(buck.getInputVoltage() < 5.0, "a short leaves no voltage, got " + buck.getInputVoltage());
            context.setBlock(new BlockPos(2, 1, 2), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(3, 1, 2), Blocks.AIR);
            feed(context);
        });
        context.runAfterDelay(40, () -> {
            near(context, 48.0, 0.5, buck.getInputVoltage(), "volts through thin wires");
            context.succeed();
        });
    }

    @GameTest(template = "empty")
    public void testLabelNamesTheScrewUnderTheCrosshair(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.INVERTER_PURE_SINE, Direction.NORTH);
        // Seen from the south, the viewer's left is west; seen from the east, it is south.
        label(context, Direction.SOUTH, -0.2, 0.0, TerminalRole.POSITIVE, DeviceTerminal.Port.INPUT);
        label(context, Direction.SOUTH, 0.2, 0.0, TerminalRole.NEGATIVE, DeviceTerminal.Port.INPUT);
        label(context, Direction.EAST, 0.0, 0.2, TerminalRole.LIVE, DeviceTerminal.Port.OUTPUT);
        label(context, Direction.EAST, 0.0, -0.2, TerminalRole.NEUTRAL, DeviceTerminal.Port.OUTPUT);
        context.succeed();
    }

    private static void label(GameTestHelper context, Direction side, double x, double z, TerminalRole role, DeviceTerminal.Port port) {
        BlockPos pos = context.absolutePos(DEVICE);
        Vec3 hit = Vec3.atCenterOf(pos).relative(side, 0.5).add(x, 0.0, z);
        DeviceTerminal got = DeviceTerminal.at(GridDevices.of(context.getLevel().getBlockEntity(pos)), side, hit);
        context.assertTrue(new DeviceTerminal(role, port).equals(got), side + ": expected " + role + ", got " + got);
    }

    /** No wire at all: a kettle in each socket of a petrol generator, and the plugs are still in after a reload. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testGeneratorSocketFeedsAKettle(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, Direction.NORTH);
        PortableGeneratorBlockEntity generator = entity(context, DEVICE);
        generator.addFuel(100000);
        generator.engine().start();
        BlockPos kettlePos = new BlockPos(5, 1, 3);
        ApplianceBlockEntity kettle = appliance(context, kettlePos, Appliance.KETTLE);
        plug(context, DEVICE, 1, kettlePos);
        context.runAfterDelay(30, () -> {
            context.assertTrue(watts(kettle) > 1500.0, "the kettle boils, got " + watts(kettle));
            var registries = context.getLevel().registryAccess();
            var saved = generator.saveWithoutMetadata(registries);
            PortableGeneratorBlockEntity copy = new PortableGeneratorBlockEntity(generator.getBlockPos(), generator.getBlockState());
            copy.loadWithComponents(saved, registries);
            context.assertTrue(context.absolutePos(kettlePos).equals(copy.outletBank().plug(1)) && copy.outletBank().plug(0) == null,
                "the plug survives a reload");
            context.setBlock(kettlePos, Blocks.AIR);
        });
        context.runAfterDelay(45, () -> {
            context.assertTrue(generator.outletBank().plug(1) == null, "no plug without its device");
            near(context, 0.0, 1.0, generator.getLastDeliveredPowerWatts(), "generator idles");
            context.succeed();
        });
    }

    /** One socket on the cheap inverter, three on the hybrid, none on the grid-tie one; both the socket and the screws are live. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testInverterSockets(GameTestHelper context) {
        clear(context);
        Block[] kinds = {VoltcraftBlocks.INVERTER_MODIFIED_SINE, VoltcraftBlocks.INVERTER_PURE_SINE,
            VoltcraftBlocks.INVERTER_HYBRID_ESS, VoltcraftBlocks.INVERTER_GRID_TIE};
        int[] sockets = {1, 2, 3, 0};
        for (int i = 0; i < kinds.length; i++) {
            place(context, DEVICE, kinds[i], Direction.SOUTH);
            int got = ScrewsAndSocketsGameTests.<OutletHost>entity(context, DEVICE).outletBank().size();
            context.assertTrue(got == sockets[i], kinds[i] + " has " + got + " sockets");
        }
        place(context, DEVICE, VoltcraftBlocks.INVERTER_PURE_SINE, Direction.SOUTH);
        source(context, new BlockPos(3, 1, 1), 48.0);
        // The supply stands behind the inverter: plus on its south side, minus round the block.
        context.setBlock(new BlockPos(3, 1, 0), VoltcraftGameTestMod.bareCable);
        context.setBlock(new BlockPos(4, 1, 0), VoltcraftGameTestMod.bareCable);
        context.setBlock(new BlockPos(4, 1, 1), VoltcraftGameTestMod.bareCable);
        context.setBlock(new BlockPos(4, 1, 2), VoltcraftGameTestMod.bareCable);
        TestWires.lead(context, DEVICE, 0, new BlockPos(3, 1, 2), new BlockPos(3, 1, 1));
        TestWires.lead(context, DEVICE, 1, new BlockPos(3, 1, 2), new BlockPos(4, 1, 2));
        BlockPos[] places = {new BlockPos(1, 1, 5), new BlockPos(5, 1, 5)};
        ApplianceBlockEntity first = appliance(context, places[0], Appliance.KETTLE);
        ApplianceBlockEntity second = appliance(context, places[1], Appliance.KETTLE);
        plug(context, DEVICE, 0, places[0]);
        plug(context, DEVICE, 1, places[1]);
        AbstractPowerConverterBlockEntity inverter = entity(context, DEVICE);
        context.runAfterDelay(50, () -> {
            near(context, 2000.0, 80.0, watts(first), "first kettle");
            near(context, 2000.0, 80.0, watts(second), "second kettle");
            near(context, 4000.0, 160.0, inverter.getOutputPowerWatts(), "inverter");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void testInverterFindsATwelveVoltBattery(GameTestHelper context) {
        chain(context, 12.8, 12.0);
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void testInverterFindsATwentyFourVoltBattery(GameTestHelper context) {
        chain(context, 25.6, 24.0);
    }

    /** A new inverter, set to nothing: house cable, wall gland, socket, extension lead and a small device at the end. */
    private static void chain(GameTestHelper context, double volts, double bank) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 || pos.getZ() == 4 ? Blocks.BRICKS : Blocks.AIR);
        }
        BlockPos at = new BlockPos(3, 1, 2);
        place(context, at, VoltcraftBlocks.INVERTER_MODIFIED_SINE, Direction.EAST);
        source(context, new BlockPos(2, 1, 1), volts);
        for (BlockPos pos : new BlockPos[]{new BlockPos(2, 1, 0), new BlockPos(1, 1, 0), new BlockPos(1, 1, 1), new BlockPos(1, 1, 2)}) {
            context.setBlock(pos, VoltcraftGameTestMod.bareCable);
        }
        TestWires.lead(context, at, 0, new BlockPos(2, 1, 2), new BlockPos(2, 1, 1));
        TestWires.lead(context, at, 1, new BlockPos(2, 1, 2), new BlockPos(1, 1, 2));
        net.minecraft.world.entity.player.Player player = context.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(VoltcraftBlocks.WALL_GLAND);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        BlockPos wall = context.absolutePos(new BlockPos(5, 1, 4));
        context.assertTrue(stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall).relative(Direction.NORTH, 0.5), Direction.NORTH, wall, false))).consumesAction(), "gland");
        WiringGameTests.fixture(context, VoltcraftBlocks.SOCKET_SINGLE, new BlockPos(7, 1, 5), Direction.SOUTH);
        WiringGameTests.line(context, WiringGameTests.mains(), Direction.DOWN, new BlockPos(3, 1, 3));
        WiringGameTests.line(context, WiringGameTests.mains(), Direction.SOUTH, new BlockPos(3, 1, 3), new BlockPos(4, 1, 3));
        WiringGameTests.line(context, WiringGameTests.mains(), Direction.NORTH, new BlockPos(6, 1, 5));
        WiringGameTests.fixture(context, VoltcraftBlocks.EXTENSION_LEAD_5, new BlockPos(6, 1, 7), Direction.UP);
        WiringGameTests.plug(context, new BlockPos(7, 1, 5), 0, new BlockPos(6, 1, 7), null);
        BlockPos tv = new BlockPos(4, 1, 7);
        ApplianceBlockEntity radio = WiringGameTests.place(context, tv, Appliance.RADIO, Direction.NORTH);
        TestCords.plugIn(context.getLevel(), entity(context, new BlockPos(6, 1, 7)), 0, context.absolutePos(tv));
        AbstractPowerConverterBlockEntity inverter = entity(context, at);
        context.runAfterDelay(100, () -> {
            near(context, bank, 0.1, inverter.getNominalInputVoltage(), "battery voltage found");
            near(context, 30.0, 0.5, watts(radio), "device at the end");
            near(context, 30.0, 1.0, inverter.getOutputPowerWatts(), "watts shown by the inverter");
            context.succeed();
        });
    }

    /** The two common sockets of a three-phase generator are on L1 and L3; the red one between them has all three. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testCommonSocketsOfTheThreePhaseGenerator(GameTestHelper context) {
        clear(context);
        place(context, DEVICE, VoltcraftBlocks.GENERATOR_THREE_PHASE, Direction.NORTH);
        ThreePhaseGeneratorBlockEntity generator = entity(context, DEVICE);
        generator.addFuel(100000);
        generator.engine().start();
        BlockPos[] places = {new BlockPos(1, 1, 3), new BlockPos(5, 1, 3)};
        for (int i = 0; i < places.length; i++) {
            appliance(context, places[i], Appliance.KETTLE);
            plug(context, DEVICE, 2 * i, places[i]);
        }
        context.runAfterDelay(40, () -> {
            var lines = generator.getElectricalDevice().output().lines();
            near(context, 8.6, 0.4, lines.get(0).amps(), "amps of L1");
            near(context, 0.0, 0.05, lines.get(1).amps(), "amps of L2");
            near(context, 8.6, 0.4, lines.get(2).amps(), "amps of L3");
            context.succeed();
        });
    }
}
