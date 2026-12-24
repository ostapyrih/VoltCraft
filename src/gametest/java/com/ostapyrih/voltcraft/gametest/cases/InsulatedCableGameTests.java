package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.InsulatedCableBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Insulated cable conducts through its two bare ends only. Laid with a player's clicks. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class InsulatedCableGameTests {
    private static final Block WIRE = VoltcraftBlocks.CONDUIT_SUPERCONDUCTOR;

    private static void clear(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    /** The player looks {@code look} and clicks {@code face} of the block at {@code target}. */
    private static void click(GameTestHelper context, Block block, BlockPos target, Direction face,
                              Direction look, boolean sneak) {
        Player player = context.makeMockPlayer(GameType.CREATIVE);
        player.setYRot(look.toYRot());
        player.setXRot(40.0F);
        player.setShiftKeyDown(sneak);
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = context.absolutePos(target);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(abs), face, abs, false)));
    }

    /** Lays a cable at {@code pos} by clicking the floor under it. */
    private static void lay(GameTestHelper context, BlockPos pos, Direction look) {
        click(context, WIRE, pos.below(), Direction.UP, look, false);
    }

    private static void assertEnds(GameTestHelper context, BlockPos pos, Direction a, Direction b) {
        BlockState expected = InsulatedCableBlock.withEnds(context.getBlockState(pos), a, b);
        context.assertTrue(context.getBlockState(pos) == expected,
            "Cable at " + pos + " must end " + a + " and " + b + ", got " + context.getBlockState(pos));
    }

    private static void source(GameTestHelper context, BlockPos pos) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        var gen = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        gen.setVoltage(48.0);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
    }

    private static CreativeLoadBlockEntity load(GameTestHelper context, BlockPos pos) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(10.0);
        return load;
    }

    private static void assertAmps(GameTestHelper context, CreativeLoadBlockEntity load, double amps, String what) {
        context.assertTrue(Math.abs(load.getLastDeliveredCurrent() - amps) < 0.1,
            what + ": expected " + amps + " A, got " + load.getLastDeliveredCurrent());
    }

    /**
     * Source at (1,1,2), (-) at z=1 and (+) at z=3; load at (5,1,3), (-) at z=2 and (+) at z=4.
     * The (+) and (-) runs lie side by side from x=2 to x=4 and must not touch.
     */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testPlusAndMinusLieSideBySide(GameTestHelper context) {
        clear(context);
        source(context, new BlockPos(1, 1, 2));
        CreativeLoadBlockEntity load = load(context, new BlockPos(5, 1, 3));
        BlockState wire = WIRE.defaultBlockState();
        Direction n = Direction.NORTH;
        Direction s = Direction.SOUTH;
        Direction e = Direction.EAST;
        Direction w = Direction.WEST;
        // (-): (1,1) east to (4,1), down to z=2 and into the load at (5,2).
        context.setBlock(new BlockPos(1, 1, 1), InsulatedCableBlock.withEnds(wire, s, e));
        context.setBlock(new BlockPos(2, 1, 1), InsulatedCableBlock.withEnds(wire, w, s));
        context.setBlock(new BlockPos(2, 1, 2), InsulatedCableBlock.withEnds(wire, n, e));
        context.setBlock(new BlockPos(3, 1, 2), InsulatedCableBlock.withEnds(wire, w, e));
        context.setBlock(new BlockPos(4, 1, 2), InsulatedCableBlock.withEnds(wire, w, e));
        context.setBlock(new BlockPos(5, 1, 2), InsulatedCableBlock.withEnds(wire, w, s));
        // (+): z=3 beside it, then z=4 into the load.
        context.setBlock(new BlockPos(1, 1, 3), InsulatedCableBlock.withEnds(wire, n, e));
        context.setBlock(new BlockPos(2, 1, 3), InsulatedCableBlock.withEnds(wire, w, e));
        context.setBlock(new BlockPos(3, 1, 3), InsulatedCableBlock.withEnds(wire, w, e));
        context.setBlock(new BlockPos(4, 1, 3), InsulatedCableBlock.withEnds(wire, w, s));
        context.setBlock(new BlockPos(4, 1, 4), InsulatedCableBlock.withEnds(wire, n, e));
        context.setBlock(new BlockPos(5, 1, 4), InsulatedCableBlock.withEnds(wire, w, n));
        context.runAtTickTime(20, () -> {
            assertAmps(context, load, 4.8, "Side by side");
            // Turning one cable away opens the circuit, though every block is still there.
            context.setBlock(new BlockPos(3, 1, 3), InsulatedCableBlock.withEnds(wire, n, s));
        });
        context.runAtTickTime(40, () -> {
            assertAmps(context, load, 0.0, "Cable turned away");
            context.succeed();
        });
    }

    /** Insulation against a terminal does not connect it. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testInsulationAgainstATerminalIsOpen(GameTestHelper context) {
        clear(context);
        source(context, new BlockPos(1, 1, 2));
        CreativeLoadBlockEntity load = load(context, new BlockPos(3, 1, 2));
        BlockState wire = WIRE.defaultBlockState();
        for (int x = 1; x <= 3; x++) {
            context.setBlock(new BlockPos(x, 1, 1), VoltcraftBlocks.CABLE_COPPER_BARE);
        }
        BlockPos corner = new BlockPos(1, 1, 3);
        context.setBlock(corner, InsulatedCableBlock.withEnds(wire, Direction.WEST, Direction.EAST));
        context.setBlock(new BlockPos(2, 1, 3), InsulatedCableBlock.withEnds(wire, Direction.WEST, Direction.EAST));
        context.setBlock(new BlockPos(3, 1, 3), InsulatedCableBlock.withEnds(wire, Direction.WEST, Direction.NORTH));
        context.runAtTickTime(20, () -> {
            assertAmps(context, load, 0.0, "Insulated side at the terminal");
            context.setBlock(corner, InsulatedCableBlock.withEnds(wire, Direction.NORTH, Direction.EAST));
        });
        context.runAtTickTime(40, () -> {
            assertAmps(context, load, 4.8, "Bare end at the terminal");
            context.succeed();
        });
    }

    /** The whole (+) line laid by clicking the floor: out of the source, round two corners, into the load. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testLaidCableFollowsThePlayerRoundCorners(GameTestHelper context) {
        clear(context);
        source(context, new BlockPos(1, 1, 2));
        CreativeLoadBlockEntity load = load(context, new BlockPos(5, 1, 2));
        for (int x = 1; x <= 5; x++) {
            context.setBlock(new BlockPos(x, 1, 1), VoltcraftBlocks.CABLE_COPPER_BARE);
        }
        lay(context, new BlockPos(1, 1, 3), Direction.SOUTH);
        lay(context, new BlockPos(1, 1, 4), Direction.SOUTH);
        for (int x = 2; x <= 5; x++) {
            lay(context, new BlockPos(x, 1, 4), Direction.EAST);
        }
        lay(context, new BlockPos(5, 1, 3), Direction.NORTH);
        assertEnds(context, new BlockPos(1, 1, 3), Direction.NORTH, Direction.SOUTH);
        assertEnds(context, new BlockPos(1, 1, 4), Direction.NORTH, Direction.EAST);
        assertEnds(context, new BlockPos(3, 1, 4), Direction.WEST, Direction.EAST);
        assertEnds(context, new BlockPos(5, 1, 4), Direction.WEST, Direction.NORTH);
        context.runAtTickTime(20, () -> {
            assertAmps(context, load, 4.8, "Line laid by hand");
            context.succeed();
        });
    }

    /** Laying a second line beside a finished one, or sneaking beside an open one, bends nothing. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testParallelLineStaysApart(GameTestHelper context) {
        clear(context);
        for (int x = 1; x <= 4; x++) {
            lay(context, new BlockPos(x, 1, 2), Direction.EAST);
        }
        for (int x = 1; x <= 4; x++) {
            lay(context, new BlockPos(x, 1, 3), Direction.EAST);
        }
        click(context, WIRE, new BlockPos(4, 1, 2), Direction.NORTH, Direction.SOUTH, true);
        for (int x = 1; x <= 4; x++) {
            assertEnds(context, new BlockPos(x, 1, 2), Direction.WEST, Direction.EAST);
            assertEnds(context, new BlockPos(x, 1, 3), Direction.WEST, Direction.EAST);
        }
        assertEnds(context, new BlockPos(4, 1, 1), Direction.WEST, Direction.EAST);
        // Without sneaking the same click turns the open end of the line.
        context.setBlock(new BlockPos(4, 1, 1), Blocks.AIR);
        click(context, WIRE, new BlockPos(4, 1, 2), Direction.NORTH, Direction.SOUTH, false);
        BlockState bent = context.getBlockState(new BlockPos(4, 1, 2));
        context.assertTrue(bent.getValue(InsulatedCableBlock.property(Direction.NORTH))
            && bent.getValue(InsulatedCableBlock.property(Direction.WEST)), "Free end must turn north: " + bent);
        context.succeed();
    }
}
