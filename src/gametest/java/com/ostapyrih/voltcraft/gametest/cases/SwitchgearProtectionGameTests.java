package com.ostapyrih.voltcraft.gametest.cases;

import com.ostapyrih.voltcraft.api.grid.ElectricalGrid;
import com.ostapyrih.voltcraft.api.grid.ProtectionEvent;
import com.ostapyrih.voltcraft.api.grid.SwitchState;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.creative.CreativeGeneratorBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.switchgear.FuseBoxBlockEntity;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.gametest.framework.GameTestGenCircuitBuilder;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/**
 * In-engine overcurrent protection: a breaker or fuse in series with a creative
 * source and a resistive creative load.
 *
 * <pre>
 *   GEN  (1,1,1) NORTH: (-) (1,1,0), (+) (1,1,2)
 *   LOAD (3,1,1) NORTH: (3,1,0), (3,1,2)
 *   (-) rail z=0: cables (1,1,0) (2,1,0) (3,1,0)
 *   (+) rail z=2: cable (1,1,2), PROTECTION (2,1,2) EAST, cable (3,1,2)
 * </pre>
 * The protective device has no node of its own, so its element is the only path
 * between the two (+) cables.
 */
@GameTestHolder("voltcrafttest")
@PrefixGameTestTemplate(false)
public class SwitchgearProtectionGameTests {

    static final BlockPos GEN_POS = new BlockPos(1, 1, 1);
    static final BlockPos LOAD_POS = new BlockPos(3, 1, 1);
    static final BlockPos PROTECTION_POS = new BlockPos(2, 1, 2);
    private static final double SOURCE_V = 48.0;

    enum Device { BREAKER, FUSE }

    static void build(GameTestHelper context, Device device, double loadOhms) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 8; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        context.setBlock(GEN_POS, VoltcraftBlocks.CREATIVE_GENERATOR.defaultBlockState()
            .setValue(CreativeGeneratorBlock.FACING, Direction.NORTH));
        context.setBlock(LOAD_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        if (device == Device.BREAKER) {
            context.setBlock(PROTECTION_POS, VoltcraftBlocks.CIRCUIT_BREAKER.defaultBlockState()
                .setValue(CircuitBreakerBlock.FACING, Direction.EAST));
        } else {
            context.setBlock(PROTECTION_POS, VoltcraftBlocks.FUSE_BOX.defaultBlockState()
                .setValue(FuseBoxBlock.FACING, Direction.EAST));
        }

        for (int x = 1; x <= 3; x++) {
            GameTestGenCircuitBuilder.setCable(context, new BlockPos(x, 1, 0), ConductorType.HEAVY_COPPER);
        }
        GameTestGenCircuitBuilder.setCable(context, new BlockPos(1, 1, 2), ConductorType.HEAVY_COPPER);
        GameTestGenCircuitBuilder.setCable(context, new BlockPos(3, 1, 2), ConductorType.HEAVY_COPPER);

        CreativeGeneratorBlockEntity gen = generator(context);
        gen.setVoltage(SOURCE_V);
        gen.setFrequency(0.0);
        gen.setInternalResistance(0.01);
        gen.setMaxCurrent(2000.0);
        gen.setEnabled(true);

        CreativeLoadBlockEntity load = load(context);
        load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_RESISTANCE);
        load.setTargetValue(loadOhms);
        load.setEnabled(true);

        GridManager grids = GridManager.get(context.getLevel());
        for (BlockPos pos : new BlockPos[]{GEN_POS, LOAD_POS, PROTECTION_POS}) {
            if (context.getLevel().getBlockEntity(context.absolutePos(pos)) instanceof KernelAttachedBlock kab) {
                grids.putAttachedBlock(kab);
            }
        }
        grids.markTopologyDirty();
    }

    private static CreativeGeneratorBlockEntity generator(GameTestHelper context) {
        return (CreativeGeneratorBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(GEN_POS));
    }

    static CreativeLoadBlockEntity load(GameTestHelper context) {
        return (CreativeLoadBlockEntity) context.getLevel().getBlockEntity(context.absolutePos(LOAD_POS));
    }

    private static CircuitBreakerBlockEntity breaker(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(PROTECTION_POS))
            instanceof CircuitBreakerBlockEntity be ? be : null;
    }

    static FuseBoxBlockEntity fuse(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(PROTECTION_POS))
            instanceof FuseBoxBlockEntity be ? be : null;
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testBreakerCarriesNominalCurrent(GameTestHelper context) {
        build(context, Device.BREAKER, 4.8); // ~10 A, well under 32 A
        context.runAtTickTime(100, () -> {
            CircuitBreakerBlockEntity cb = breaker(context);
            context.assertTrue(cb != null, "Breaker must have a block entity");
            context.assertFalse(cb.isTripped(), "Breaker must not trip at nominal current");
            double i = load(context).getLastDeliveredCurrent();
            context.assertTrue(i > 8.0 && i < 12.0, "Load must draw ~10 A through the breaker, got: " + i);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public void testBreakerTripsOnShortCircuit(GameTestHelper context) {
        build(context, Device.BREAKER, 0.05); // ~800 A, above the 320 A magnetic threshold
        context.runAtTickTime(20, () -> {
            CircuitBreakerBlockEntity cb = breaker(context);
            context.assertTrue(cb != null && cb.isTripped(), "Breaker must trip magnetically on a short circuit");
            context.assertTrue(context.getBlockState(PROTECTION_POS).getValue(CircuitBreakerBlock.TRIPPED),
                "Blockstate must show the trip");
            double i = load(context).getLastDeliveredCurrent();
            context.assertTrue(Math.abs(i) < 0.5, "No current may flow after the trip, got: " + i);
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 340)
    public void testBreakerTripsThermallyOnOverload(GameTestHelper context) {
        build(context, Device.BREAKER, 0.75); // ~64 A = 2x rated: trips after ~13 s
        context.runAtTickTime(200, () -> context.assertFalse(breaker(context).isTripped(),
            "Thermal trip must be delayed at 2x rated current"));
        context.runAtTickTime(310, () -> {
            context.assertTrue(breaker(context).isTripped(), "Breaker must trip thermally at 2x rated current");
            context.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public void testFuseCarriesNominalCurrent(GameTestHelper context) {
        build(context, Device.FUSE, 4.8); // ~10 A, under 30 A
        context.runAtTickTime(100, () -> {
            FuseBoxBlockEntity fb = fuse(context);
            context.assertTrue(fb != null, "Fuse box must have a block entity");
            context.assertFalse(fb.isBlown(), "Fuse must not blow at nominal current");
            double i = load(context).getLastDeliveredCurrent();
            context.assertTrue(i > 8.0 && i < 12.0, "Load must draw ~10 A through the fuse, got: " + i);
            context.succeed();
        });
    }

    /** The fuse blows once, is told once, and only a new cartridge makes the box ready again. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public void testFuseBlowsOnShortCircuit(GameTestHelper context) {
        List<ProtectionEvent.Kind> told = new ArrayList<>();
        Consumer<ProtectionEvent> listener = event -> {
            if (event.pos().equals(context.absolutePos(PROTECTION_POS))) {
                told.add(event.kind());
            }
        };
        NeoForge.EVENT_BUS.addListener(ProtectionEvent.class, listener);
        build(context, Device.FUSE, 0.05);
        Player player = context.makeMockPlayer(GameType.SURVIVAL);
        context.startSequence().thenIdle(20).thenExecute(() -> {
            FuseBoxBlockEntity fb = fuse(context);
            context.assertTrue(fb != null && fb.isBlown(), "Fuse must blow on a short circuit");
            context.assertTrue(context.getBlockState(PROTECTION_POS).getValue(FuseBoxBlock.BLOWN),
                "Blockstate must show the blown fuse");
            double i = load(context).getLastDeliveredCurrent();
            context.assertTrue(Math.abs(i) < 0.5, "No current may flow after the fuse blew, got: " + i);
            state(context, SwitchState.TRIPPED);
            context.assertTrue(told.equals(List.of(ProtectionEvent.Kind.TRIPPED)), "One event for one blow, got " + told);
            context.useBlock(PROTECTION_POS, player);
        }).thenIdle(3).thenExecute(() -> {
            state(context, SwitchState.OPEN);
            context.assertTrue(told.size() == 1, "An empty box is not ready, got " + told);
            load(context).setTargetValue(4.8);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoltcraftItems.FUSE_CARTRIDGE_32A));
            context.useBlock(PROTECTION_POS, player);
        }).thenIdle(5).thenExecute(() -> {
            NeoForge.EVENT_BUS.unregister(listener);
            state(context, SwitchState.CLOSED);
            context.assertTrue(told.equals(List.of(ProtectionEvent.Kind.TRIPPED, ProtectionEvent.Kind.RESET)), "A new cartridge, got " + told);
        }).thenSucceed();
    }

    private static void state(GameTestHelper context, SwitchState expected) {
        SwitchState actual = ElectricalGrid.switchState(context.getLevel(), context.absolutePos(PROTECTION_POS)).orElse(null);
        context.assertTrue(actual == expected, "Fuse box: expected " + expected + ", got " + actual);
    }
}
