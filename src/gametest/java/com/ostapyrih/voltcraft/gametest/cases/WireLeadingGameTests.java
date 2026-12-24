package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.conversion.InverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.FixtureBlock;
import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A player leads a wire from terminal to terminal, click by click. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class WireLeadingGameTests {
    private static final Direction N = Direction.NORTH;
    private static final Direction S = Direction.SOUTH;
    private static final Direction DOWN = Direction.DOWN;

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    private static void room(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                for (int y = 0; y < 5; y++) {
                    context.setBlock(at(x, y, z), y == 0 || z == 7 ? Blocks.SMOOTH_STONE : Blocks.AIR);
                }
            }
        }
    }

    private static Player player(GameTestHelper context, ItemStack wire) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        wire.setCount(64);
        player.setItemInHand(InteractionHand.MAIN_HAND, wire);
        return player;
    }

    private static ItemStack wire(WireColor color) {
        return ((WireItem) VoltcraftItems.CABLE_COPPER_INSULATED).of(color);
    }

    /** Clicks the surface behind {@code face} of the block space at {@code pos}. */
    private static boolean lead(GameTestHelper context, Player player, BlockPos pos, Direction face) {
        BlockPos wall = context.absolutePos(pos.relative(face));
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(
            Vec3.atCenterOf(wall).relative(face.getOpposite(), 0.5), face.getOpposite(), wall, false))).consumesAction();
    }

    /** Clicks a device on {@code side}, {@code right} pixels to the viewer's right of its middle. */
    private static boolean device(GameTestHelper context, Player player, BlockPos pos, Direction side, double right) {
        BlockPos target = context.absolutePos(pos);
        Vec3 hit = Vec3.atCenterOf(target).relative(side, 0.5);
        if (side.getAxis().isHorizontal()) {
            hit = hit.relative(side.getCounterClockWise(), right / 16.0);
        }
        return WireLeading.clickEndpoint(context.getLevel(), player, player.getMainHandItem(), target, side, hit);
    }

    private static WireRun run(GameTestHelper context, BlockPos pos, Direction face, WireColor color) {
        return context.getLevel().getBlockEntity(context.absolutePos(pos)) instanceof WiringBlockEntity wiring
            ? wiring.run(face, color == null ? WireRun.MAINS_LANE : color.ordinal()) : null;
    }

    private static void source(GameTestHelper context, BlockPos pos, double volts, double hz) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState().setValue(CreativeGeneratorBlock.FACING, N));
        var source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        source.setVoltage(volts);
        source.setFrequency(hz);
        source.setInternalResistance(0.001);
        source.setEnabled(true);
    }

    private static CreativeLoadBlockEntity load(GameTestHelper context, BlockPos pos) {
        context.setBlock(pos, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState().setValue(CreativeLoadBlock.FACING, N));
        var load = (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(pos));
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(10.0);
        load.setEnabled(true);
        return load;
    }

    /** From terminal to terminal, past a third device whose terminal is the same colour, which stays alone. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testWireGoesOnlyWhereThePlayerLeadsIt(GameTestHelper context) {
        room(context);
        source(context, at(1, 1, 3), 48.0, 0.0);
        CreativeLoadBlockEntity passed = load(context, at(3, 1, 3));
        CreativeLoadBlockEntity load = load(context, at(5, 1, 3));
        Player player = player(context, wire(WireColor.RED));
        context.assertTrue(device(context, player, at(1, 1, 3), S, 0.0), "The wire must start at the plus");
        for (int x = 2; x <= 4; x++) {
            context.assertTrue(lead(context, player, at(x, 1, 4), DOWN), "Leading on to " + x);
        }
        context.assertTrue(run(context, at(3, 1, 4), DOWN, WireColor.RED).ends().size() == 2, "The wire goes past the second device");
        context.assertTrue(device(context, player, at(5, 1, 3), S, 0.0), "The wire must end at the load");
        context.assertTrue(player.getMainHandItem().getCount() == 59, "Five blocks of wire, left " + player.getMainHandItem().getCount());
        // The held red wire turns black at the minus.
        context.assertTrue(device(context, player, at(1, 1, 3), N, 0.0), "The wire must start at the minus");
        context.assertTrue(((WireItem) player.getMainHandItem().getItem()).color(player.getMainHandItem()) == WireColor.BLACK, "Black for the minus");
        for (int x = 2; x <= 4; x++) {
            lead(context, player, at(x, 1, 2), DOWN);
        }
        context.assertTrue(device(context, player, at(5, 1, 3), N, 0.0), "The minus must end at the load");
        context.startSequence().thenIdle(20).thenExecute(() -> {
            context.assertTrue(Math.abs(load.getLastDeliveredCurrent() - 4.8) < 0.1, "amps in the load: " + load.getLastDeliveredCurrent());
            context.assertTrue(Math.abs(passed.getLastDeliveredCurrent()) < 0.01, "amps in the device passed by: " + passed.getLastDeliveredCurrent());
        }).thenSucceed();
    }

    /** A wire that lies next to a terminal or another wire joins neither, not even when the device beside it changes. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testWireJoinsNothingByItself(GameTestHelper context) {
        room(context);
        source(context, at(3, 1, 3), 48.0, 0.0);
        Player player = player(context, wire(WireColor.RED));
        lead(context, player, at(1, 1, 4), DOWN);
        lead(context, player, at(2, 1, 4), DOWN);
        lead(context, player, at(3, 1, 4), DOWN);
        context.assertTrue(run(context, at(3, 1, 4), DOWN, WireColor.RED).ends().size() == 1, "Must not take the plus by itself");
        Player other = player(context, wire(WireColor.RED));
        lead(context, other, at(4, 1, 4), DOWN);
        context.assertTrue(run(context, at(4, 1, 4), DOWN, WireColor.RED).ends().isEmpty(), "Must not join another wire by itself");
        context.getLevel().updateNeighborsAt(context.absolutePos(at(3, 1, 3)), VoltcraftBlocks.CREATIVE_GENERATOR);
        context.assertTrue(run(context, at(3, 1, 4), DOWN, WireColor.RED).ends().size() == 1, "Nor when the device changes");
        context.assertTrue(device(context, player, at(3, 1, 3), S, 0.0), "Clicked, it joins");
        context.assertTrue(run(context, at(3, 1, 4), DOWN, WireColor.RED).ends().size() == 2, "The end is on the plus");
        context.succeed();
    }

    /** The way of a new player: battery to inverter, inverter to a socket on the wall. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public void testBatteryInverterSocket(GameTestHelper context) {
        room(context);
        BlockPos inverter = at(2, 1, 3);
        BlockPos socket = at(5, 2, 6);
        context.setBlock(inverter, VoltcraftBlocks.INVERTER_PURE_SINE.defaultBlockState().setValue(InverterBlock.FACING, N));
        context.setBlock(socket, VoltcraftBlocks.SOCKET_SINGLE.defaultBlockState().setValue(FixtureBlock.FACING, N));
        Player player = player(context, new ItemStack(VoltcraftItems.CABLE_MAINS));
        // Facing north: battery screws south, 230 V screws east, sockets elsewhere.
        context.assertTrue(!device(context, player, inverter, N, 0.0), "No screws on the front");
        context.assertTrue(player.getMainHandItem().getCount() == 64, "Nothing laid at a side without screws");
        // The click as the game sends it: the wire comes before the window of the inverter.
        BlockPos clicked = context.absolutePos(inverter);
        var event = CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, clicked,
            new BlockHitResult(Vec3.atCenterOf(clicked).relative(Direction.EAST, 0.5), Direction.EAST, clicked, false));
        context.assertTrue(event.isCanceled(), "The window must stay shut");
        context.assertTrue(run(context, at(3, 1, 3), DOWN, null) != null, "The cable goes onto L and N");
        context.assertTrue(lead(context, player, at(4, 1, 3), DOWN), "On along the floor");
        context.assertTrue(lead(context, player, at(4, 1, 4), DOWN) && lead(context, player, at(4, 1, 5), DOWN), "Along the wall");
        context.assertTrue(lead(context, player, at(4, 1, 6), DOWN), "Up to the wall");
        context.assertTrue(lead(context, player, at(5, 1, 6), DOWN), "Round a corner");
        context.assertTrue(lead(context, player, at(5, 1, 6), S), "Up the wall");
        context.assertTrue(device(context, player, socket, N, 0.0), "Into the socket");
        context.assertTrue(!run(context, at(5, 1, 6), S, null).hasLooseEnd(), "Both ends are fixed");
        Player dc = player(context, wire(WireColor.RED));
        context.assertTrue(device(context, dc, inverter, S, -3.0), "One screw of the battery side");
        dc = player(context, wire(WireColor.RED));
        context.assertTrue(device(context, dc, inverter, S, 3.0), "The other one");
        context.assertTrue(run(context, at(2, 1, 4), DOWN, WireColor.RED) != null && run(context, at(2, 1, 4), DOWN, WireColor.BLACK) != null,
            "Red and black, each on its screw");
        context.succeed();
    }

    /** Straight off the screw, at a turn where the player clicked, straight onto the other screw, and nothing filled in. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testWireLiesWhereItWasLaid(GameTestHelper context) {
        room(context);
        BlockPos inverter = at(2, 1, 2);
        context.setBlock(inverter, VoltcraftBlocks.INVERTER_PURE_SINE.defaultBlockState().setValue(InverterBlock.FACING, N));
        Player player = player(context, wire(WireColor.RED));
        context.assertTrue(device(context, player, inverter, S, -3.0), "One screw of the battery side");
        WireColor color = ((WireItem) player.getMainHandItem().getItem()).color(player.getMainHandItem());
        int column = run(context, at(2, 1, 3), DOWN, color).at(Direction.Axis.X);
        context.assertTrue(column == 5 || column == 11, "In line with the screw, not at " + column);
        lead(context, player, at(2, 1, 4), DOWN);
        lead(context, player, at(2, 1, 5), DOWN);
        context.assertTrue(run(context, at(2, 1, 5), DOWN, color).at(Direction.Axis.X) == column, "Straight on it keeps its line");
        BlockPos wall = context.absolutePos(at(3, 0, 5));
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(
            new Vec3(wall.getX() + 0.5, wall.getY() + 1.0, wall.getZ() + 0.7), Direction.UP, wall, false)));
        context.assertTrue(run(context, at(3, 1, 5), DOWN, color).at(Direction.Axis.Z) == 11, "At a turn it takes the line that was clicked");
        context.assertTrue(run(context, at(2, 1, 5), DOWN, color).at(Direction.Axis.Z) == 11, "And the corner is there as well");
        int left = player.getMainHandItem().getCount();
        lead(context, player, at(6, 1, 5), DOWN);
        context.assertTrue(player.getMainHandItem().getCount() == left - 1 && run(context, at(4, 1, 5), DOWN, color) == null, "Nothing is filled in");
        context.assertTrue(run(context, at(6, 1, 5), DOWN, color).ends().isEmpty(), "A piece laid apart stays apart");
        context.succeed();
    }

    /** The lid of a battery: a click near a pole starts there. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public void testBatteryPoleOnTheLid(GameTestHelper context) {
        room(context);
        context.setBlock(at(3, 1, 3), VoltcraftBlocks.BATTERY_BLOCK_LIFEPO4);
        var battery = (com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(at(3, 1, 3)));
        BlockPos target = context.absolutePos(at(3, 1, 3));
        for (BlockPos outside : battery.getTerminalPositions()) {
            Player player = player(context, wire(WireColor.RED));
            Vec3 towards = Vec3.atLowerCornerOf(outside.subtract(target)).scale(0.3);
            context.assertTrue(WireLeading.clickEndpoint(context.getLevel(), player, player.getMainHandItem(), target, Direction.UP,
                Vec3.atCenterOf(target).add(towards.x, 0.5, towards.z)), "A pole takes the wire");
            context.assertTrue(context.getLevel().getBlockEntity(outside) instanceof WiringBlockEntity, "The wire starts at that pole");
        }
        context.succeed();
    }
}
