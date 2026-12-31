package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.ostapyrih.voltcraft.simulation.generation.PanelShade;
import com.ostapyrih.voltcraft.simulation.generation.SolarIrradianceSimulation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Devices with a shape of their own: sockets can be hit, screws are reached, panels lean. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class DeviceShapeGameTests {
    private static final BlockPos PLACE = new BlockPos(3, 1, 3);

    private static BlockState place(GameTestHelper context, Block block, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        context.setBlock(PLACE, state);
        return state;
    }

    /** Whoever aims at a socket from the front hits it, whichever way the block looks. */
    @GameTest(template = "empty")
    public void testSocketsOfGeneratorsCanBeHit(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos pos = context.absolutePos(PLACE);
        for (Block block : new Block[]{VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, VoltcraftBlocks.GENERATOR_THREE_PHASE}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = place(context, block, facing);
                OutletHost host = (OutletHost) context.getLevel().getBlockEntity(pos);
                VoxelShape shape = state.getShape(context.getLevel(), pos);
                for (int i = 0; i < host.outletBank().size(); i++) {
                    Vec3 socket = Vec3.atLowerCornerOf(pos).add(host.outletPosition(i));
                    Vec3 front = Vec3.atLowerCornerOf(facing.getNormal());
                    BlockHitResult hit = shape.clip(socket.add(front.scale(2.0)), socket.subtract(front.scale(0.3)), pos);
                    context.assertTrue(hit != null, block + " " + facing + ": nothing at socket " + i);
                    int found = OutletBank.outletAt(context.getLevel(), pos, hit.getDirection(), hit.getLocation());
                    context.assertTrue(found == i, block + " " + facing + ": socket " + found + " instead of " + i);
                }
                context.setBlock(PLACE, net.minecraft.world.level.block.Blocks.AIR);
            }
        }
        context.succeed();
    }

    @GameTest(template = "empty")
    public void testNoSourceIsAFullCube(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        for (Block block : new Block[]{VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER, VoltcraftBlocks.GENERATOR_THREE_PHASE,
            VoltcraftBlocks.GENERATOR_HAND_CRANK, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE, VoltcraftBlocks.SOLAR_PANEL_CONCENTRATOR}) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = place(context, block, facing);
                BlockPos pos = context.absolutePos(PLACE);
                context.assertFalse(state.isCollisionShapeFullBlock(context.getLevel(), pos), block + " is a cube");
                // A wire ends at a screw 4 pixels above the ground in the plane of the block.
                double top = state.getShape(context.getLevel(), pos).max(Direction.Axis.Y);
                context.assertTrue(top >= 5.0 / 16.0 && top <= 1.0, block + " " + facing + " is " + top + " high");
            }
        }
        context.succeed();
    }

    /** In the morning a panel that leans to the east beats a flat one, and leaning keeps it on its wires. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testPanelLeansToTheMorningSun(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        BlockPos other = new BlockPos(5, 1, 3);
        BlockState flat = place(context, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE, Direction.EAST);
        context.setBlock(other, flat);
        BlockPos pos = context.absolutePos(PLACE);
        SolarPanelBlockEntity panel = (SolarPanelBlockEntity) context.getLevel().getBlockEntity(pos);
        for (int i = 0; i < 2; i++) {
            context.useBlock(PLACE);
        }
        context.assertTrue(context.getBlockState(PLACE).getValue(SolarPanelBlock.TILT) == 2, "not tilted");
        context.assertTrue(context.getLevel().getBlockEntity(pos) == panel, "the panel lost its state");
        SolarPanelBlockEntity level = (SolarPanelBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(other));
        // All tests share one clock and others set it to noon, so the morning lasts only as long as this call.
        BatteryChargerGameTests.between(context, 1.6, 2.0, light(context, panel, 2000L) / light(context, level, 2000L), "morning light at 45 degrees to that of a flat panel");
        context.runAfterDelay(20, () -> {
            BatteryChargerGameTests.between(context, 0.69, 0.76, panel.getCurrentIrradiance() / level.getCurrentIrradiance(), "the same at noon, from the running panels");
            context.succeed();
        });
    }

    private static SolarPanelBlockEntity panel(GameTestHelper context, BlockPos at, Direction facing, int tilt) {
        context.setBlock(at, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(SolarPanelBlock.TILT, tilt));
        return (SolarPanelBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(at));
    }

    /** Light on {@code panel} at a time of day; the clock of the world is put back. */
    private static double light(GameTestHelper context, SolarPanelBlockEntity panel, long time) {
        long before = context.getLevel().getDayTime();
        context.getLevel().setDayTime(time);
        double light = SolarIrradianceSimulation.calculateIrradiance(context.getLevel(), panel.getBlockPos(), panel.getPanelType(),
            PanelShade.Surface.of(panel.getBlockState()), new PanelShade());
        context.getLevel().setDayTime(before);
        return light;
    }

    /** With the sun at 45 degrees, panels that lean 45 degrees block after block hide 29% of each other. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testLeaningPanelsShadeTheRowBehind(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        SolarPanelBlockEntity behind = panel(context, new BlockPos(2, 1, 3), Direction.EAST, 2);
        SolarPanelBlockEntity front = panel(context, new BlockPos(3, 1, 3), Direction.EAST, 2);
        SolarPanelBlockEntity aside = panel(context, new BlockPos(2, 1, 5), Direction.EAST, 2);
        context.runAfterDelay(20, () -> {
            double full = light(context, front, 3000L);
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, aside, 3000L) / full, "a panel in another row");
            // 12% of the light comes from the sky and has no shadow.
            BatteryChargerGameTests.between(context, 0.62, 0.82, light(context, behind, 3000L) / full, "the panel behind");
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, behind, 6000L) / light(context, front, 6000L), "at noon");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 100)
    public void testFlatPanelsDoNotShadeEachOtherButAWallDoes(GameTestHelper context) {
        PortablePowerGameTests.floor(context);
        SolarPanelBlockEntity one = panel(context, new BlockPos(2, 1, 3), Direction.NORTH, 0);
        SolarPanelBlockEntity two = panel(context, new BlockPos(3, 1, 3), Direction.NORTH, 0);
        SolarPanelBlockEntity glass = panel(context, new BlockPos(2, 1, 5), Direction.NORTH, 0);
        for (int y = 1; y <= 3; y++) {
            context.setBlock(new BlockPos(4, y, 3), Blocks.STONE);
            context.setBlock(new BlockPos(3, y, 5), Blocks.GLASS);
        }
        context.runAfterDelay(20, () -> {
            double evening = light(context, one, 9000L);
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, two, 9000L) / evening, "beside a flat panel");
            BatteryChargerGameTests.between(context, 0.10, 0.14, light(context, two, 3000L) / evening, "behind a wall in the morning");
            BatteryChargerGameTests.between(context, 0.999, 1.001, light(context, glass, 3000L) / evening, "behind glass");
            context.succeed();
        });
    }
}
