package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.gametest.framework.GameTestCircuitBuilder;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The sun rises on a panel; on its own, for the clock is the same for all tests of a batch. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class DawnGameTests {

    private static void clock(GameTestHelper context, long time) {
        context.getLevel().setDayTime(time);
    }

    /** Runs a morning four times as fast as the game and counts how often the output goes out again. */
    private static void morning(GameTestHelper context, double share, int dropsAllowed) {
        GameTestCircuitBuilder.setBatterySoc(context, 0.5);
        boolean[] on = new boolean[1];
        int[] drops = new int[1];
        for (int tick = 1; tick <= 400; tick++) {
            long time = 4L * tick;
            context.runAtTickTime(tick, () -> {
                clock(context, time);
                double watts = GameTestCircuitBuilder.getMppt(context).getOutputPowerWatts();
                if (on[0] && watts < 0.5) {
                    drops[0]++;
                }
                on[0] = watts >= 0.5;
            });
        }
        context.runAtTickTime(402, () -> {
            double peak = GameTestCircuitBuilder.getSolar(context).getPeakPowerAvailable();
            double watts = GameTestCircuitBuilder.getMppt(context).getOutputPowerWatts();
            clock(context, 6000L);
            context.assertTrue(peak > 50.0, "the sun is up, got " + peak + " W");
            context.assertTrue(drops[0] <= dropsAllowed, "the output went out " + drops[0] + " times");
            context.assertTrue(watts > share * peak, "gives " + watts + " of " + peak + " W");
            context.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 500, batch = "dawn")
    public void testControllerIsSteadyWhileTheSunRises(GameTestHelper context) {
        GameTestCircuitBuilder.buildCircuit(context);
        morning(context, 0.85, 0);
    }

    /** A weaker panel in series holds the other back, so both peaks together are never reached. */
    @GameTest(template = "empty", skyAccess = true, timeoutTicks = 500, batch = "dawn_unlike")
    public void testUnlikePanelsInSeriesSettle(GameTestHelper context) {
        GameTestCircuitBuilder.buildCircuit(context);
        BlockPos second = new BlockPos(2, 1, 0);
        BlockPos at = context.absolutePos(second);
        for (int y = at.getY() + 1; y <= 320; y++) {
            context.getLevel().setBlock(at.atY(y), Blocks.AIR.defaultBlockState(), 2);
        }
        // Its plus goes to the minus of the first.
        context.setBlock(second, VoltcraftBlocks.SOLAR_PANEL_THIN_FILM.defaultBlockState().setValue(SolarPanelBlock.FACING, Direction.WEST));
        GridManager.get(context.getLevel()).markTopologyDirty();
        morning(context, 0.9, 7);
    }
}
