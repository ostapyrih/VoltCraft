package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.example.appliances.Appliance;
import com.example.appliances.ApplianceBlockEntity;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wires through a wall that stays whole. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class WallGlandGameTests {
    private static final Direction N = Direction.NORTH;
    private static final Direction S = Direction.SOUTH;

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    /** A floor, and a wall {@code thick} blocks thick from z = 3. */
    private static void house(GameTestHelper context, int thick) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 || pos.getZ() >= 3 && pos.getZ() < 3 + thick ? Blocks.BRICKS : Blocks.AIR);
        }
    }

    /** Clicks the wall from the north. */
    private static boolean place(GameTestHelper context, BlockPos wall) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(VoltcraftBlocks.WALL_GLAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos clicked = context.absolutePos(wall);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(clicked).relative(N, 0.5), N, clicked, false))).consumesAction();
    }

    private static boolean isGland(GameTestHelper context, BlockPos pos, Direction facing) {
        return context.getBlockState(pos).is(VoltcraftBlocks.WALL_GLAND) && context.getBlockState(pos).getValue(FixtureBlock.FACING) == facing;
    }

    /** Generator and ground rod outside, a socket with a kettle inside, two blocks of wall between them. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testSocketBehindAWall(GameTestHelper context) {
        house(context, 2);
        WiringGameTests.source(context, at(1, 1, 1), 230.0, 50.0);
        context.assertTrue(place(context, at(3, 1, 3)), "It must go into the wall");
        context.assertTrue(isGland(context, at(3, 1, 2), N) && isGland(context, at(3, 1, 5), S), "One cap on each side");
        WiringGameTests.fixture(context, VoltcraftBlocks.SOCKET_SINGLE, at(5, 1, 5), S);
        ApplianceBlockEntity kettle = WiringGameTests.place(context, at(5, 1, 7), Appliance.KETTLE, S);
        WiringGameTests.line(context, WiringGameTests.mains(), Direction.DOWN, at(1, 1, 2));
        WiringGameTests.line(context, WiringGameTests.mains(), S, at(1, 1, 2), at(2, 1, 2));
        WiringGameTests.line(context, WiringGameTests.mains(), N, at(4, 1, 5));
        WiringGameTests.plug(context, at(5, 1, 5), 0, at(5, 1, 7), null);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            WiringGameTests.near(context, 1980.0, WiringGameTests.watts(kettle), "kettle inside");
            context.setBlock(at(3, 1, 2), Blocks.AIR);
            context.assertTrue(context.getBlockState(at(3, 1, 5)).isAir(), "Both caps go together");
        }).thenIdle(20).thenExecute(() ->
            WiringGameTests.near(context, 0.0, WiringGameTests.watts(kettle), "kettle without the gland")).thenSucceed();
    }

    /** The yellow-green core goes through too. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testEarthGoesThroughTheWall(GameTestHelper context) {
        house(context, 1);
        for (int y = -3; y <= 0; y++) {
            context.setBlock(at(5, y, 1), Blocks.DIRT);
        }
        context.assertTrue(place(context, at(3, 1, 3)), "It must go into the wall");
        context.getLevel().setBlockAndUpdate(context.absolutePos(at(5, 1, 1)), VoltcraftBlocks.GROUND_ROD.defaultBlockState());
        for (int i = 0; i < 2; i++) {
            com.ostapyrih.voltcraft.block.wiring.GroundRodBlock.drive(context.getLevel(), context.absolutePos(at(5, 1, 1)), context.getBlockState(at(5, 1, 1)));
        }
        context.startSequence().thenIdle(2).thenExecute(() -> {
            context.assertTrue(com.ostapyrih.voltcraft.block.wiring.WireLaying.lay(context.getLevel(), context.absolutePos(at(4, 1, 1)), Direction.DOWN,
                com.ostapyrih.voltcraft.block.cable.ConductorType.INSULATED_COPPER, com.ostapyrih.voltcraft.simulation.wire.WireColor.EARTH, true), "earth wire");
            for (BlockPos pos : new BlockPos[]{at(4, 1, 2)}) {
                context.assertTrue(com.ostapyrih.voltcraft.block.wiring.WireLaying.lay(context.getLevel(), context.absolutePos(pos), Direction.DOWN,
                    com.ostapyrih.voltcraft.block.cable.ConductorType.INSULATED_COPPER, com.ostapyrih.voltcraft.simulation.wire.WireColor.EARTH, true), "earth wire");
                context.assertTrue(com.ostapyrih.voltcraft.block.wiring.WireLaying.lay(context.getLevel(), context.absolutePos(pos), S,
                    com.ostapyrih.voltcraft.block.cable.ConductorType.INSULATED_COPPER, com.ostapyrih.voltcraft.simulation.wire.WireColor.EARTH, true), "earth wire up the wall");
            }
        }).thenIdle(20).thenExecute(() -> {
            GridManager grid = GridManager.get(context.getLevel());
            double ohms = Earthing.ohms(grid, context.getLevel(), context.absolutePos(at(3, 1, 4)));
            context.assertTrue(ohms < 100.0, "earth inside the house: " + ohms + " ohms");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public void testItNeedsAWallWithSpaceBehind(GameTestHelper context) {
        house(context, 4);
        context.assertTrue(place(context, at(1, 1, 3)), "Four blocks are not too thick");
        context.assertTrue(isGland(context, at(1, 1, 7), S), "The far side");
        context.setBlock(at(5, 1, 7), Blocks.BRICKS);
        context.assertTrue(!place(context, at(5, 1, 3)), "Five blocks are too thick");
        context.assertTrue(context.getBlockState(at(5, 1, 2)).isAir(), "Nothing may be left behind");
        context.setBlock(at(3, 1, 4), Blocks.AIR);
        context.setBlock(at(3, 1, 3), Blocks.CHEST);
        context.assertTrue(!place(context, at(3, 1, 3)), "Not through a chest");
        context.setBlock(at(1, 1, 3), Blocks.AIR);
        context.succeedWhen(() -> {
            context.assertTrue(context.getBlockState(at(1, 1, 2)).isAir() && context.getBlockState(at(1, 1, 7)).isAir(), "Both caps fall off");
            int dropped = context.getEntities(net.minecraft.world.entity.EntityType.ITEM).stream()
                .filter(item -> ((ItemEntity) item).getItem().is(VoltcraftBlocks.WALL_GLAND.asItem())).mapToInt(item -> ((ItemEntity) item).getItem().getCount()).sum();
            context.assertTrue(dropped == 1, "One item comes back, got " + dropped);
        });
    }
}
