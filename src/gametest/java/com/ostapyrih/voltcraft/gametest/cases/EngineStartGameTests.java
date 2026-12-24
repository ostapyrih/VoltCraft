package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.RecoilEngine;
import com.ostapyrih.voltcraft.block.entity.generation.ThreePhaseGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class EngineStartGameTests {
    private static final BlockPos GENERATOR = new BlockPos(2, 1, 2);

    @SuppressWarnings("unchecked")
    private static <T> T entity(GameTestHelper context, BlockPos pos) {
        return (T) context.getLevel().getBlockEntity(context.absolutePos(pos));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public void testGeneratorStartsByHandAndStopsWithoutBurningOn(GameTestHelper context) {
        context.setBlock(GENERATOR, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER);
        PortableGeneratorBlockEntity generator = entity(context, GENERATOR);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
        context.useBlock(GENERATOR, player);
        double full = generator.getRemainingFuelTicks();
        int[] pulls = {0};
        double[] left = {0.0};
        for (int i = 0; i < RecoilEngine.COLD_PULLS_MAX; i++) {
            context.runAtTickTime(20 + i * (RecoilEngine.PULL_TICKS + 1), () -> {
                if (!generator.isRunning()) {
                    context.assertTrue(generator.getRemainingFuelTicks() == full, "A still engine must not burn fuel");
                    context.useBlock(GENERATOR, player);
                    pulls[0]++;
                    context.assertFalse(generator.isActiveSource(), "No output before the engine is up to speed");
                }
            });
        }
        context.runAtTickTime(130, () -> {
            context.assertTrue(generator.isRunning() && generator.isActiveSource(), "It must run after " + pulls[0] + " pulls");
            context.assertTrue(pulls[0] >= RecoilEngine.COLD_PULLS_MIN, "A cold engine caught on pull " + pulls[0]);
            context.assertTrue(generator.getRemainingFuelTicks() < full, "A running engine burns fuel");
            player.setShiftKeyDown(true);
            context.useBlock(GENERATOR, player);
            context.assertFalse(generator.isRunning(), "Sneaking and clicking must stop it");
            left[0] = generator.getRemainingFuelTicks();
        });
        context.runAtTickTime(160, () -> {
            context.assertTrue(generator.getRemainingFuelTicks() == left[0], "A stopped engine must not burn fuel");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testThreePhaseGeneratorWaitsForItsCord(GameTestHelper context) {
        context.setBlock(GENERATOR, VoltcraftBlocks.GENERATOR_THREE_PHASE);
        ThreePhaseGeneratorBlockEntity generator = entity(context, GENERATOR);
        generator.addFuel(100000);
        context.runAtTickTime(20, () -> {
            context.assertFalse(generator.isRunning(), "Fuel alone must not start it");
            generator.engine().start();
        });
        context.runAtTickTime(30, () -> {
            context.assertTrue(generator.isRunning(), "It must run once started");
            generator.engine().stop(context.getLevel(), context.absolutePos(GENERATOR));
            context.assertFalse(generator.isRunning(), "It must stop by hand");
            context.succeed();
        });
    }

    /** Pulls are drawn anew every time: 60 cold starts give every number from two to five. */
    @GameTest(template = "empty", timeoutTicks = 1600)
    public void testTheNumberOfPullsVaries(GameTestHelper context) {
        RecoilEngine[] engines = new RecoilEngine[60];
        int[] pulls = new int[engines.length];
        for (int i = 0; i < engines.length; i++) {
            engines[i] = new RecoilEngine();
        }
        for (int round = 0; round < RecoilEngine.COLD_PULLS_MAX; round++) {
            context.runAtTickTime(1 + round * (RecoilEngine.PULL_TICKS + 1), () -> {
                for (int i = 0; i < engines.length; i++) {
                    if (!engines[i].isOn()) {
                        engines[i].pull(context.getLevel(), context.absolutePos(GENERATOR), true);
                        engines[i].pull(context.getLevel(), context.absolutePos(GENERATOR), true);
                        pulls[i]++;
                    }
                }
            });
        }
        context.runAtTickTime(80, () -> {
            Set<Integer> seen = new HashSet<>();
            for (int i = 0; i < engines.length; i++) {
                context.assertTrue(engines[i].isOn(), "Every engine must catch within five pulls");
                seen.add(pulls[i]);
            }
            context.assertTrue(seen.equals(Set.of(2, 3, 4, 5)), "Pulls seen: " + seen);
            context.succeed();
        });
    }
}
