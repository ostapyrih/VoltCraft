package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.item.battery.CellCare;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.item.battery.BatteryCellItem;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Frequency relays of real sources, and loose cells following the air around their owner. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class FrequencyAndAirGameTests {
    private static final BlockPos FUEL = new BlockPos(1, 1, 3);
    private static final BlockPos CREATIVE = new BlockPos(4, 1, 3);

    /** A fuel generator (50 Hz) and a creative one side by side between two wires. */
    private static void parallel(GameTestHelper context, double hz) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 5; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int x = 1; x <= 4; x++) {
            context.setBlock(new BlockPos(x, 1, 2), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(x, 1, 4), VoltcraftGameTestMod.bareCable);
        }
        context.setBlock(FUEL, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.defaultBlockState()
            .setValue(PortableGeneratorBlock.FACING, Direction.NORTH));
        fuel(context).addFuel(2000);
        fuel(context).engine().start();
        context.setBlock(new BlockPos(0, 1, 2), VoltcraftGameTestMod.bareCable);
        TestWires.lead(context, FUEL, 0, TestWires.at(1, 1, 4), TestWires.at(0, 1, 4), TestWires.at(0, 1, 3), TestWires.at(0, 1, 2));
        TestWires.lead(context, FUEL, 1, TestWires.at(1, 1, 4), TestWires.at(2, 1, 4));
        context.setBlock(CREATIVE, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        creative(context).setVoltage(230.0);
        creative(context).setInternalResistance(1.0);
        creative(context).setFrequency(hz);
        creative(context).setEnabled(true);
    }

    private static PortableGeneratorBlockEntity fuel(GameTestHelper context) {
        return (PortableGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(FUEL));
    }

    private static CreativeGeneratorBlockEntity creative(GameTestHelper context) {
        return (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(CREATIVE));
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testDifferentFrequenciesTripBothSources(GameTestHelper context) {
        parallel(context, 60.0);
        // Building elsewhere rebuilds every circuit; the relay must keep counting through that.
        for (int t = 1; t < 20; t++) {
            boolean place = t % 2 == 1;
            context.runAfterDelay(t, () -> context.setBlock(new BlockPos(0, 5, 0),
                place ? VoltcraftGameTestMod.bareCable : net.minecraft.world.level.block.Blocks.AIR));
        }
        context.runAfterDelay(20, () -> {
            context.assertTrue(fuel(context).isBreakerOpen() && !creative(context).isEnabled(),
                "50 and 60 Hz on one line must disconnect both sources");
            context.assertTrue(fuel(context).isRunning(), "the engine itself runs on");
            Player player = context.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            context.useBlock(FUEL, player);
            context.assertTrue(!fuel(context).isBreakerOpen(), "an empty hand closes the breaker again");
        });
        context.runAfterDelay(40, () -> {
            context.assertTrue(!fuel(context).isBreakerOpen(), "nothing left to clash with");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testEqualFrequenciesShareTheLine(GameTestHelper context) {
        parallel(context, 50.0);
        context.runAfterDelay(30, () -> {
            context.assertTrue(!fuel(context).isBreakerOpen() && creative(context).isEnabled(),
                "sources of one frequency run in parallel");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testLooseCellTakesTheAirTemperature(GameTestHelper context) {
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(context.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        long air = Math.round(AmbientTemperature.now(context.getLevel(), player.blockPosition()));
        ItemStack hot = new ItemStack(VoltcraftItems.BATTERY_18650_LI_ION);
        ItemStack cold = hot.copy();
        BatteryCellItem.setTemperature(hot, air + 6.0);
        BatteryCellItem.setTemperature(cold, air - 20.0);
        context.onEachTick(() -> {
            if (context.getLevel().getGameTime() % 20 == 0) {
                double now = AmbientTemperature.now(context.getLevel(), player.blockPosition());
                CellCare.carry(hot, context.getLevel(), now);
                CellCare.carry(cold, context.getLevel(), now);
            }
        });
        context.runAfterDelay(45, () -> {
            double h = BatteryCellItem.getTemperature(hot);
            double c = BatteryCellItem.getTemperature(cold);
            context.assertTrue(h < air + 5.8 && h > air + 5.3, "a hot cell cools gradually, got " + h + " in " + air);
            context.assertTrue(c > air - 19.3 && c < air - 17.8, "a cold cell warms gradually, got " + c + " in " + air);
            context.succeed();
        });
    }
}
