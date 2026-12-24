package com.ostapyrih.voltcraft.gametest.cases;

import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlock;
import com.example.appliances.ApplianceBlockEntity;
import com.example.appliances.ExampleMod;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBlockEntity;
import com.ostapyrih.voltcraft.gametest.framework.TestCords;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ground rods, the earth core of cables and cords, and what they do for a wet device. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class EarthingGameTests {
    static final BlockPos SOURCE = new BlockPos(3, 4, 1);
    static final BlockPos BREAKER = new BlockPos(3, 4, 3);
    static final BlockPos LAMP = new BlockPos(3, 4, 5);
    static final BlockPos EARTH_WIRE = new BlockPos(4, 4, 1);
    static final BlockPos ROD = new BlockPos(5, 4, 1);

    static void ground(GameTestHelper context) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 5, 7)) {
            context.setBlock(pos, pos.getY() == 0 ? Blocks.SMOOTH_STONE : pos.getY() < 4 ? Blocks.DIRT : Blocks.AIR);
        }
    }

    private static boolean drive(GameTestHelper context, BlockPos pos) {
        return GroundRodBlock.drive(context.getLevel(), context.absolutePos(pos), context.getBlockState(pos));
    }

    static void rod(GameTestHelper context) {
        context.setBlock(ROD, VoltcraftBlocks.GROUND_ROD);
        drive(context, ROD);
        drive(context, ROD);
    }

    static void mains(GameTestHelper context, BlockPos pos, Direction face) {
        context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(pos), face, ConductorType.MAINS_CABLE, null, true),
            "no room for a cable at " + pos);
    }

    private static void wire(GameTestHelper context, WireColor color, BlockPos pos) {
        context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(pos), Direction.DOWN,
            ConductorType.INSULATED_COPPER, color, true), "no room for a wire at " + pos);
    }

    static void earthWire(GameTestHelper context, BlockPos pos) {
        context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(pos), Direction.DOWN,
            ConductorType.INSULATED_COPPER, WireColor.EARTH, true), "no room for a wire at " + pos);
    }

    private static double ohms(GameTestHelper context, BlockPos pos) {
        return Earthing.ohms(GridManager.get(context.getLevel()), context.getLevel(), context.absolutePos(pos));
    }

    static void source(GameTestHelper context, BlockPos pos) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        CreativeGeneratorBlockEntity source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        source.setVoltage(230.0);
        source.setFrequency(50.0);
        source.setEnabled(true);
    }

    /** Source, mains cable, breaker, mains cable, lamp. */
    static void circuit(GameTestHelper context, Block breaker) {
        ground(context);
        source(context, SOURCE);
        context.setBlock(BREAKER, breaker.defaultBlockState().setValue(CircuitBreakerBlock.FACING, Direction.NORTH));
        context.setBlock(LAMP, ExampleMod.APPLIANCES.get(Appliance.LAMP).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.SOUTH));
        mains(context, SOURCE.south(), Direction.DOWN);
        mains(context, LAMP.north(), Direction.DOWN);
    }

    static void wetLamp(GameTestHelper context) {
        BlockPos water = LAMP.south();
        for (Direction side : new Direction[]{Direction.EAST, Direction.WEST, Direction.SOUTH}) {
            context.setBlock(water.relative(side), Blocks.GLASS);
        }
        context.setBlock(water, Blocks.WATER);
    }

    private static double watts(GameTestHelper context, BlockPos pos) {
        return ((ApplianceBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos))).getElectricalDevice().input().reading().watts();
    }

    private static boolean touch(GameTestHelper context, Husk husk) {
        return ShockHazard.touchCase(context.getLevel(), context.absolutePos(LAMP), husk);
    }

    private static float lost(Husk husk) {
        return husk.getMaxHealth() - husk.getHealth();
    }

    @GameTest(template = "empty")
    public void testRodNeedsThreeBlocksOfSoil(GameTestHelper context) {
        ground(context);
        context.setBlock(ROD, VoltcraftBlocks.GROUND_ROD);
        context.assertTrue(drive(context, ROD), "second section");
        context.assertTrue(ohms(context, ROD) == Double.POSITIVE_INFINITY, "two blocks are too shallow");
        context.assertTrue(drive(context, ROD), "third section");
        double dirt = ohms(context, ROD);
        context.assertTrue(Math.abs(dirt - 33.5) < 0.5, "three metres in loam are 33.5 ohms, got " + dirt);
        context.assertFalse(drive(context, ROD), "it must stop at rock");
        for (int y = 1; y < 4; y++) {
            context.setBlock(new BlockPos(5, y, 1), Blocks.CLAY);
        }
        context.assertTrue(ohms(context, ROD) < dirt / 2.0, "clay conducts better");
        BlockState state = context.getBlockState(ROD);
        int sections = Block.getDrops(state, context.getLevel(), context.absolutePos(ROD), null).stream().mapToInt(stack -> stack.getCount()).sum();
        context.assertTrue(sections == 3, "three sections come back, got " + sections);
        context.setBlock(new BlockPos(5, 2, 1), Blocks.AIR);
        context.assertTrue(ohms(context, ROD) == Double.POSITIVE_INFINITY, "a cave under it takes its earth away");
        context.succeed();
    }

    /** Two single wires bring no earth to the lamp, and the supply decides what a wet case does. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public void testWetCaseIsLiveWithoutEarth(GameTestHelper context) {
        ground(context);
        source(context, SOURCE);
        context.setBlock(LAMP, ExampleMod.APPLIANCES.get(Appliance.LAMP).get().defaultBlockState().setValue(ApplianceBlock.FACING, Direction.SOUTH));
        for (int z = 2; z <= 4; z++) {
            wire(context, WireColor.BROWN, new BlockPos(3, 4, z));
        }
        // The neutral screws are on the far sides of both.
        for (int[] at : new int[][]{{3, 0}, {2, 0}, {2, 1}, {2, 2}, {2, 3}, {2, 4}, {2, 5}, {2, 6}, {3, 6}}) {
            wire(context, WireColor.BLUE, new BlockPos(at[0], 4, at[1]));
        }
        Husk husk = context.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 4, 6));
        context.startSequence().thenIdle(20).thenExecute(() -> {
            context.assertTrue(watts(context, LAMP) > 50.0, "the lamp burns");
            for (Direction side : Direction.Plane.HORIZONTAL) {
                context.setBlock(LAMP.above().relative(side), Blocks.GLASS);
            }
            context.setBlock(LAMP.above(), Blocks.WATER);
        }).thenIdle(20).thenExecute(() -> {
            context.assertFalse(touch(context, husk), "a supply without earth drives nothing through a body");
            rod(context);
            earthWire(context, EARTH_WIRE);
        }).thenIdle(20).thenExecute(() -> {
            context.assertTrue(touch(context, husk) && lost(husk) > 5.0F, "an earthed one does, lost " + lost(husk));
            BlockPos second = new BlockPos(5, 4, 5);
            context.setBlock(second, VoltcraftBlocks.GROUND_ROD);
            drive(context, second);
            drive(context, second);
            earthWire(context, new BlockPos(4, 4, 5));
        }).thenIdle(20).thenExecute(() -> {
            context.assertFalse(touch(context, husk), "the lamp's own rod keeps its case at a few volts");
            double leak = ShockHazard.caseFault(context.getLevel(), context.absolutePos(LAMP)).leakAmps();
            context.assertTrue(Math.abs(leak - 230.0 / 1067.0) < 0.005, "the leak flows through both rods, got " + leak);
        }).thenSucceed();
    }

    /** The mains cable takes the leak back to the source's frame, with or without a rod. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testEarthMakesAWetCaseSafe(GameTestHelper context) {
        circuit(context, VoltcraftBlocks.CIRCUIT_BREAKER);
        rod(context);
        earthWire(context, EARTH_WIRE);
        wetLamp(context);
        Husk husk = context.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 4, 6));
        context.runAfterDelay(30, () -> {
            context.assertTrue(Math.abs(ohms(context, LAMP) - 33.5) < 0.5, "earth reaches the lamp, got " + ohms(context, LAMP));
            context.assertFalse(touch(context, husk), "the case is at earth potential");
            context.assertTrue(watts(context, LAMP) > 50.0, "an ordinary breaker leaves it on");
            double leak = ShockHazard.caseFault(context.getLevel(), context.absolutePos(LAMP)).leakAmps();
            context.assertTrue(Math.abs(leak - 0.23) < 0.005, "230 V through 1 kilohm, got " + leak);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public void testResidualBreakerOpensForAWetLamp(GameTestHelper context) {
        circuit(context, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        context.runAfterDelay(30, () -> {
            context.assertFalse(context.getBlockState(BREAKER).getValue(CircuitBreakerBlock.TRIPPED), "a dry lamp leaks nothing");
            context.assertTrue(watts(context, LAMP) > 50.0, "the lamp burns");
            wetLamp(context);
        });
        context.runAfterDelay(80, () -> {
            context.assertTrue(context.getBlockState(BREAKER).getValue(CircuitBreakerBlock.TRIPPED), "it opens before anybody touches the lamp");
            context.assertTrue(watts(context, LAMP) < 1.0, "the lamp is off");
            context.succeed();
        });
    }

    /** Rod, wire, panel, mains cable, socket, cord, kettle. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testEarthGoesThroughPanelSocketAndPlug(GameTestHelper context) {
        ground(context);
        for (BlockPos pos : BlockPos.betweenClosed(0, 4, 7, 7, 5, 7)) {
            context.setBlock(pos, Blocks.SMOOTH_STONE);
        }
        BlockPos panel = new BlockPos(5, 4, 6);
        BlockPos socket = new BlockPos(3, 4, 6);
        BlockPos kettle = new BlockPos(3, 4, 4);
        context.setBlock(panel, VoltcraftBlocks.DISTRIBUTION_PANEL.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        context.setBlock(socket, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, Direction.NORTH));
        context.setBlock(kettle, ExampleMod.APPLIANCES.get(Appliance.KETTLE).get().defaultBlockState());
        mains(context, new BlockPos(4, 4, 6), Direction.SOUTH);
        context.setBlock(ROD, Blocks.AIR);
        BlockPos rod = new BlockPos(7, 4, 6);
        context.setBlock(rod, VoltcraftBlocks.GROUND_ROD);
        drive(context, rod);
        drive(context, rod);
        context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(new BlockPos(6, 4, 6)), Direction.SOUTH,
            ConductorType.INSULATED_COPPER, WireColor.EARTH, true), "earth wire beside the panel");
        context.assertTrue(ohms(context, kettle) == Double.POSITIVE_INFINITY, "not plugged in");
        String problem = TestCords.plugIn(context.getLevel(), (OutletBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(socket)),
            0, context.absolutePos(kettle));
        context.assertTrue(problem == null, "plug: " + problem);
        context.assertTrue(Math.abs(ohms(context, kettle) - 33.5) < 0.5, "earth reaches the kettle, got " + ohms(context, kettle));
        context.succeed();
    }
}
