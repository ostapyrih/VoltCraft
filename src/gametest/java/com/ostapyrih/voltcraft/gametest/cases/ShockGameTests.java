package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.block.wiring.GroundRodBlock;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.WiringBlock;
import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.gametest.framework.TestWires;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Who gets a shock, in the dry and in water, and what keeps it off. */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class ShockGameTests {
    /** The source stands at x = 3; its live wire runs along x = 1, its neutral along x = 5. */
    private static final BlockPos LIVE = new BlockPos(1, 1, 5);
    private static final BlockPos NEUTRAL = new BlockPos(5, 1, 5);
    private static final BlockPos BREAKER = new BlockPos(1, 1, 3);
    private static final BlockPos SPARE = new BlockPos(1, 1, 0);

    /** The source stands on earthed ground, like any house supply. */
    private static void rig(GameTestHelper context, double volts, Block inLive) {
        floatingRig(context, volts, inLive);
        rodAt(context, ROD);
        earthWire(context, ROD.north());
    }

    static final BlockPos ROD = new BlockPos(3, 1, 3);

    static double rodAt(GameTestHelper context, BlockPos pos) {
        for (int depth = 1; depth <= 3; depth++) {
            context.setBlock(pos.below(depth), Blocks.CLAY);
        }
        context.setBlock(pos, VoltcraftBlocks.GROUND_ROD);
        for (int i = 0; i < 2; i++) {
            GroundRodBlock.drive(context.getLevel(), context.absolutePos(pos), context.getBlockState(pos));
        }
        double ohms = GroundRodBlock.ohms(context.getLevel(), context.absolutePos(pos), context.getBlockState(pos));
        context.assertTrue(ohms < 100.0, "the rod must reach soil, got " + ohms);
        return ohms;
    }

    static void earthWire(GameTestHelper context, BlockPos pos) {
        context.assertTrue(WireLaying.lay(context.getLevel(), context.absolutePos(pos), Direction.DOWN,
            ConductorType.INSULATED_COPPER, WireColor.EARTH, true), "no room for a wire at " + pos);
    }

    /** Leads the loose end of an earth wire onto a bare cable, which a player has to do by hand. */
    static void ontoCable(GameTestHelper context, BlockPos pos, Direction side) {
        BlockPos at = context.absolutePos(pos);
        WireLaying.Turned turned = WireLaying.turnEnd(context.getLevel(), at,
            WireLaying.at(context.getLevel(), at).runs().stream().filter(run -> run.color() == WireColor.EARTH).findFirst().orElseThrow(), side);
        context.assertTrue(turned == WireLaying.Turned.JOINED, "earth wire onto the cable: " + turned);
    }

    /** A second rod whose wire touches the live cable behind the breaker; the resistance of both rods together. */
    static double faultThroughSoil(GameTestHelper context, Block breaker) {
        rig(context, 230.0, breaker);
        double ohms = rodAt(context, new BlockPos(2, 1, 5));
        earthWire(context, FAULT_WIRE);
        ontoCable(context, FAULT_WIRE, Direction.WEST);
        return ohms + GroundRodBlock.ohms(context.getLevel(), context.absolutePos(ROD), context.getBlockState(ROD));
    }

    static final BlockPos FAULT_WIRE = new BlockPos(2, 1, 4);

    /** One conductor of a supply without earth is safe to touch; both at once are not. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testFloatingSupplyShocksOnlyBetweenItsWires(GameTestHelper context) {
        floatingRig(context, 230.0, null);
        context.runAfterDelay(10, () -> {
            Husk one = body(context, LIVE);
            context.runAfterDelay(20, () -> {
                context.assertTrue(lost(one) == 0.0F, "no way back to the source, lost " + lost(one));
                one.discard();
                Husk both = pool(context, 2);
                context.runAfterDelay(25, () -> {
                    context.assertTrue(lost(both) > 0.0F, "between both wires in water it hurts");
                    context.succeed();
                });
            });
        });
    }

    /** Neutral earthed, live wire onto the same earth: a short circuit for an ordinary breaker. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testLiveOnEarthTripsAnOrdinaryBreaker(GameTestHelper context) {
        rig(context, 230.0, VoltcraftBlocks.CIRCUIT_BREAKER);
        context.runAfterDelay(10, () -> {
            context.assertFalse(tripped(context, BREAKER), "nothing is wrong yet");
            earthWire(context, ROD.south());
            earthWire(context, FAULT_WIRE);
            ontoCable(context, FAULT_WIRE, Direction.WEST);
        });
        context.runAfterDelay(35, () -> {
            context.assertTrue(tripped(context, BREAKER), "live to earth is a short circuit");
            context.succeed();
        });
    }

    /** Two supplies on one ground rod stay two circuits for a meter. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testCommonEarthKeepsCircuitsApart(GameTestHelper context) {
        rig(context, 230.0, null);
        context.setBlock(LIVE, Blocks.AIR);
        context.setBlock(NEUTRAL, Blocks.AIR);
        BlockPos small = ROD.south(2);
        context.setBlock(small, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        CreativeGeneratorBlockEntity source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(small));
        source.setVoltage(24.0);
        source.setFrequency(50.0);
        source.setEnabled(true);
        context.setBlock(small.west(), VoltcraftGameTestMod.bareCable);
        context.setBlock(small.east(), VoltcraftGameTestMod.bareCable);
        earthWire(context, ROD.south());
        context.runAfterDelay(20, () -> {
            GridManager grid = GridManager.get(context.getLevel());
            BlockPos low = context.absolutePos(small.west());
            BlockPos high = context.absolutePos(LIVE.north());
            context.assertTrue(grid.getIslandAt(low) == grid.getIslandAt(high), "the earth wires join them");
            double lowVolts = CircuitProbe.wire(grid, low).volts();
            double highVolts = CircuitProbe.wire(grid, high).volts();
            context.assertTrue(Math.abs(lowVolts - 24.0) < 0.5, "24 V supply, got " + lowVolts);
            context.assertTrue(Math.abs(highVolts - 230.0) < 1.0, "230 V supply, got " + highVolts);
            context.succeed();
        });
    }

    /** Without earth at the source the same fault does nothing. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testLiveOnEarthDoesNothingToAFloatingSupply(GameTestHelper context) {
        floatingRig(context, 230.0, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        rodAt(context, new BlockPos(2, 1, 5));
        earthWire(context, FAULT_WIRE);
        ontoCable(context, FAULT_WIRE, Direction.WEST);
        context.runAfterDelay(35, () -> {
            context.assertFalse(tripped(context, BREAKER), "no current can flow");
            context.succeed();
        });
    }

    /** Two rods and the soil between them pass far too little for an ordinary breaker. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testFaultThroughSoilNeedsAResidualBreaker(GameTestHelper context) {
        faultThroughSoil(context, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        context.runAfterDelay(35, () -> {
            context.assertTrue(tripped(context, BREAKER), "it sees the missing current");
            context.succeed();
        });
    }

    static void floatingRig(GameTestHelper context, double volts, Block inLive) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 4, 7)) {
            context.setBlock(pos, pos.getY() == 0 ? Blocks.SMOOTH_STONE : Blocks.AIR);
        }
        BlockPos supply = new BlockPos(3, 1, 1);
        context.setBlock(supply, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        CreativeGeneratorBlockEntity source = (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(supply));
        source.setVoltage(volts);
        source.setFrequency(50.0);
        source.setEnabled(volts > 0.0);
        for (int z = 1; z <= 5; z++) {
            context.setBlock(new BlockPos(1, 1, z), VoltcraftGameTestMod.bareCable);
            context.setBlock(new BlockPos(5, 1, z), VoltcraftGameTestMod.bareCable);
        }
        context.setBlock(new BlockPos(2, 1, 1), VoltcraftGameTestMod.bareCable);
        context.setBlock(new BlockPos(4, 1, 1), VoltcraftGameTestMod.bareCable);
        if (inLive != null) {
            context.setBlock(BREAKER, inLive.defaultBlockState().setValue(CircuitBreakerBlock.FACING, Direction.NORTH));
        }
    }

    private static Husk body(GameTestHelper context, BlockPos pos) {
        return context.spawnWithNoFreeWill(EntityType.HUSK, pos);
    }

    private static float lost(LivingEntity living) {
        return living.getMaxHealth() - living.getHealth();
    }

    private static boolean tripped(GameTestHelper context, BlockPos pos) {
        return context.getBlockState(pos).getValue(CircuitBreakerBlock.TRIPPED);
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testLiveHurtsAndNeutralDoesNot(GameTestHelper context) {
        rig(context, 230.0, null);
        context.runAfterDelay(10, () -> {
            Husk live = body(context, LIVE);
            Husk neutral = body(context, NEUTRAL);
            context.runAfterDelay(8, () -> {
                context.assertTrue(lost(live) > 5.0F, "230 V hurts, lost " + lost(live));
                context.assertTrue(lost(neutral) == 0.0F, "the neutral does not, lost " + lost(neutral));
                context.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public void testGlovesHoldUpTo1000Volts(GameTestHelper context) {
        rig(context, 230.0, null);
        context.runAfterDelay(10, () -> {
            Husk husk = body(context, LIVE);
            husk.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(VoltcraftItems.ELECTRICIAN_GLOVES));
            context.runAfterDelay(25, () -> {
                int worn = husk.getOffhandItem().getDamageValue();
                context.assertTrue(lost(husk) == 0.0F, "gloves stop 230 V, lost " + lost(husk));
                context.assertTrue(worn >= 1 && worn <= 6, "and wear slowly, got " + worn);
                ((CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(new BlockPos(3, 1, 1)))).setVoltage(3000.0);
                context.runAfterDelay(10, () -> {
                    context.assertTrue(lost(husk) > 5.0F, "3000 V goes through them");
                    context.succeed();
                });
            });
        });
    }

    /** It opens after one weak hit; an ordinary breaker, and one that does not feed the place, stay closed. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testResidualBreakerCutsTheShock(GameTestHelper context) {
        rig(context, 230.0, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        context.setBlock(SPARE, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER.defaultBlockState().setValue(CircuitBreakerBlock.FACING, Direction.NORTH));
        context.runAfterDelay(10, () -> {
            Husk husk = body(context, LIVE);
            context.runAfterDelay(30, () -> {
                context.assertTrue(tripped(context, BREAKER), "the residual-current breaker opens");
                context.assertFalse(tripped(context, SPARE), "the one on another branch stays");
                context.assertTrue(lost(husk) > 0.0F && lost(husk) <= 1.0F, "one weak hit, lost " + lost(husk));
                context.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testOrdinaryBreakerDoesNotHelp(GameTestHelper context) {
        rig(context, 230.0, VoltcraftBlocks.CIRCUIT_BREAKER);
        context.runAfterDelay(10, () -> {
            Husk husk = body(context, LIVE);
            context.runAfterDelay(15, () -> {
                context.assertFalse(tripped(context, BREAKER), "a body draws far too little for it");
                context.assertTrue(lost(husk) > 5.0F, "and is hurt in full");
                context.succeed();
            });
        });
    }

    /** A pool along the end of the live wire, with a swimmer {@code far} blocks from it. */
    private static Husk pool(GameTestHelper context, int far) {
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 5, 6, 2, 7)) {
            boolean edge = pos.getZ() != 6 || pos.getX() == 6;
            if (edge && !context.getBlockState(pos).is(VoltcraftGameTestMod.bareCable)) {
                context.setBlock(pos, Blocks.GLASS);
            }
        }
        context.setBlock(new BlockPos(0, 1, 6), Blocks.GLASS);
        context.setBlock(new BlockPos(0, 2, 6), Blocks.GLASS);
        for (int x = 1; x <= 5; x++) {
            context.setBlock(new BlockPos(x, 1, 6), Blocks.WATER);
            context.setBlock(new BlockPos(x, 2, 6), Blocks.WATER);
        }
        return body(context, new BlockPos(1 + far, 1, 6));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testLiveWireInWaterReachesASwimmer(GameTestHelper context) {
        rig(context, 230.0, null);
        context.runAfterDelay(10, () -> {
            Husk near = pool(context, 0);
            near.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoltcraftItems.ELECTRICIAN_GLOVES));
            Husk far = body(context, new BlockPos(4, 1, 6));
            context.runAfterDelay(20, () -> {
                context.assertTrue(lost(near) > 3.0F, "gloves do not help in water, lost " + lost(near));
                context.assertTrue(lost(far) > 0.0F && lost(far) < lost(near), "weaker further away, lost " + lost(far));
                context.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testResidualBreakerSavesASwimmer(GameTestHelper context) {
        rig(context, 230.0, VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER);
        context.runAfterDelay(10, () -> {
            Husk husk = pool(context, 0);
            context.runAfterDelay(45, () -> {
                context.assertTrue(tripped(context, BREAKER), "it opens");
                context.assertTrue(lost(husk) <= 1.0F, "one weak hit, lost " + lost(husk));
                context.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testDeadWireInWaterIsHarmless(GameTestHelper context) {
        rig(context, 0.0, null);
        Husk husk = pool(context, 0);
        context.runAfterDelay(45, () -> {
            context.assertTrue(lost(husk) == 0.0F, "no voltage, no shock, lost " + lost(husk));
            context.succeed();
        });
    }

    /** The end of the live line is an insulated wire: the swimmer beside it feels nothing. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public void testInsulatedWireInWaterIsHarmless(GameTestHelper context) {
        rig(context, 230.0, null);
        BlockPos supply = new BlockPos(3, 1, 1);
        for (int z = 1; z <= 5; z++) {
            context.setBlock(new BlockPos(1, 1, z), Blocks.AIR);
        }
        context.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
        TestWires.lead(context, supply, 1, new BlockPos(2, 1, 1), new BlockPos(1, 1, 1), new BlockPos(1, 1, 2),
            new BlockPos(1, 1, 3), new BlockPos(1, 1, 4), new BlockPos(1, 1, 5), LIVE.south());
        context.runAfterDelay(10, () -> {
            for (int x = 0; x <= 2; x++) {
                context.setBlock(new BlockPos(x, 1, 7), Blocks.GLASS);
            }
            context.setBlock(new BlockPos(0, 1, 6), Blocks.GLASS);
            context.setBlock(new BlockPos(2, 1, 6), Blocks.GLASS);
            context.setBlock(new BlockPos(1, 1, 6), Blocks.WATER);
            WireLaying.lay(context.getLevel(), context.absolutePos(new BlockPos(1, 1, 6)), Direction.DOWN,
                ConductorType.INSULATED_COPPER, WireColor.BROWN, true);
            context.assertBlockState(new BlockPos(1, 1, 6), state -> state.is(VoltcraftBlocks.WIRING)
                && state.getValue(WiringBlock.WATERLOGGED), () -> "a wire laid under water keeps the water");
            Husk husk = body(context, new BlockPos(1, 1, 6));
            context.runAfterDelay(45, () -> {
                context.assertBlockPresent(VoltcraftBlocks.WIRING, LIVE);
                context.assertTrue(husk.isInWater(), "it swims");
                context.assertTrue(lost(husk) == 0.0F, "insulated, lost " + lost(husk));
                context.succeed();
            });
        });
    }
}
