package com.ostapyrih.voltcraft.gametest.framework;

import com.ostapyrih.voltcraft.gametest.VoltcraftGameTestMod;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.conversion.EuConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.conversion.EuConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.PortableGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.generation.PortableGeneratorBlock;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Reusable test circuit builder for generator GameTests.
 *
 * <p>Layout inside the 8x8x8 boundary (y=1 plane):
 * <pre>
 *   GEN (2,1,1) SOUTH: both screws at (2,1,0)
 *   EU  (2,1,3) SOUTH: input screws at (2,1,2), output (2,1,4) and (1,1,3)
 *   LOAD  (5,1,6) NORTH behind the EU output bus (dark by design: the EU
 *         output pair is reserved open, energy leaves via the TR API)
 *   LOAD2 (0,1,1) NORTH, direct: (-) (0,1,0), (+) (0,1,2)
 *   LOAD3 (1,2,1) NORTH, second direct branch one level up:
 *         (-) (1,2,0) and (+) (1,2,2)
 * </pre>
 *
 * <p>Neutral runs along z=0. Live starts at the joint (3,1,2), feeds the EU converter from there and climbs to y=2
 * for the direct loads.
 */
public class GameTestGenCircuitBuilder {

    public static final BlockPos GEN_POS = new BlockPos(2, 1, 1);
    public static final BlockPos EU_POS = new BlockPos(2, 1, 3);
    public static final BlockPos LOAD_POS = new BlockPos(5, 1, 6);
    public static final BlockPos LOAD2_POS = new BlockPos(0, 1, 1);
    // LOAD3 sits one level up so its terminals hang off the rail from above:
    // with LOAD3 at (1,1,1) its (+) terminal would occupy DIRECT_PLUS_MID, and a
    // cut there would leave a terminal node that keeps bridging the rail.
    public static final BlockPos LOAD3_POS = new BlockPos(1, 2, 1);

    // Key cable positions for fault injection:
    public static final BlockPos EU_IN_MINUS_TAP = new BlockPos(1, 1, 1);
    public static final BlockPos EU_OUT_PLUS = new BlockPos(2, 1, 4);
    public static final BlockPos LOAD2_PLUS_CABLE = new BlockPos(0, 1, 2);
    /** Feeds both direct loads, but not the EU converter. */
    public static final BlockPos DIRECT_PLUS_MID = new BlockPos(2, 2, 2);
    private static final BlockPos LIVE_JOINT = new BlockPos(3, 1, 2);

    public static void buildPlant(GameTestHelper context) {
        ServerLevel world = context.getLevel();
        // Lay stone floor at Y=0, clear the 8x8x8 volume.
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 8; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }

        // 1. Portable generator at (2,1,1) facing SOUTH, its screws at (2,1,0) (fuel added by each test).
        context.setBlock(GEN_POS, VoltcraftBlocks.GENERATOR_PORTABLE_INVERTER.defaultBlockState()
            .setValue(PortableGeneratorBlock.FACING, Direction.SOUTH));

        // 2. EU converter at (2,1,3) facing SOUTH (input from the north side).
        context.setBlock(EU_POS, VoltcraftBlocks.CONVERTER_EU.defaultBlockState()
            .setValue(EuConverterBlock.FACING, Direction.SOUTH));

        // 3. Creative load behind the EU output at (5,1,6) facing NORTH.
        context.setBlock(LOAD_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));

        // 4. Direct load at the west rail end, (0,1,1) facing NORTH:
        // terminals (-) (0,1,0) and (+) (0,1,2) sit on the rail cables.
        context.setBlock(LOAD2_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));

        // 5. Second direct load above the rail mid at (1,2,1) facing NORTH:
        // terminals (-) (1,2,0) and (+) (1,2,2) sit on riser cables above the
        // rail cables (1,1,0) and (1,1,2), which stay pure cable nodes.
        context.setBlock(LOAD3_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));

        ConductorType thin = ConductorType.INSULATED_COPPER;
        // Neutral: row z=0 under the direct loads, and (1,1,1) for the EU converter.
        setCable(context, new BlockPos(0, 1, 0), thin);
        setCable(context, new BlockPos(1, 1, 0), thin);
        setCable(context, new BlockPos(1, 2, 0), thin);
        setCable(context, EU_IN_MINUS_TAP, thin);
        // Live: a joint at (3,1,2), from there one level up to the direct loads.
        setCable(context, LIVE_JOINT, thin);
        setCable(context, new BlockPos(3, 2, 2), thin);
        setCable(context, DIRECT_PLUS_MID, thin);
        setCable(context, new BlockPos(1, 2, 2), thin);
        setCable(context, new BlockPos(0, 2, 2), thin);
        setCable(context, LOAD2_PLUS_CABLE, thin);
        leads(context);

        // EU Out(-) -> load row (-): (1,1,3) -> (1,1,4) -> (1,1,5) -> (2..5,1,5).
        setCable(context, new BlockPos(1, 1, 3), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(1, 1, 4), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(1, 1, 5), ConductorType.HEAVY_COPPER);
        for (int x = 2; x <= 5; x++) {
            setCable(context, new BlockPos(x, 1, 5), ConductorType.HEAVY_COPPER);
        }

        // EU Out(+) -> load row (+): (2,1,4) -> (0,1,4) -> (0,1,5..7) -> (1..5,1,7).
        setCable(context, EU_OUT_PLUS, ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(0, 1, 4), ConductorType.HEAVY_COPPER);
        for (int z = 5; z <= 7; z++) {
            setCable(context, new BlockPos(0, 1, z), ConductorType.HEAVY_COPPER);
        }
        for (int x = 1; x <= 5; x++) {
            setCable(context, new BlockPos(x, 1, 7), ConductorType.HEAVY_COPPER);
        }

        // All loads start disabled with 0W target; each test enables its own.
        // (Fresh CreativeLoad defaults to enabled 10-ohm resistive, which would
        // overload the generator bus before any test configures it.)
        setLoadWatts(context, LOAD_POS, 0.0);
        setLoadWatts(context, LOAD2_POS, 0.0);
        setLoadWatts(context, LOAD3_POS, 0.0);

        // Explicit grid registration (placement hooks are not guaranteed to fire
        // inside the gametest world before the first island rebuild).
        GridManager grids = GridManager.get(world);
        registerAttached(context, grids, GEN_POS);
        registerAttached(context, grids, EU_POS);
        registerAttached(context, grids, LOAD_POS);
        registerAttached(context, grids, LOAD2_POS);
        registerAttached(context, grids, LOAD3_POS);
        grids.markTopologyDirty();
    }

    private static void registerAttached(GameTestHelper context, GridManager grids, BlockPos localPos) {
        var be = context.getLevel().getBlockEntity(context.absolutePos(localPos));
        if (be instanceof com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock kab) {
            grids.putAttachedBlock(kab);
        }
    }

    private static void leads(GameTestHelper context) {
        BlockPos back = new BlockPos(2, 1, 0);
        TestWires.lead(context, GEN_POS, 0, back, new BlockPos(1, 1, 0));
        TestWires.lead(context, GEN_POS, 1, back, new BlockPos(3, 1, 0), new BlockPos(3, 1, 1), LIVE_JOINT);
        BlockPos input = new BlockPos(2, 1, 2);
        TestWires.lead(context, EU_POS, 0, input, LIVE_JOINT);
        TestWires.lead(context, EU_POS, 1, input, new BlockPos(1, 1, 2), EU_IN_MINUS_TAP);
    }

    public static void setCable(GameTestHelper context, BlockPos localPos, ConductorType type) {
        Block visual = type == ConductorType.INSULATED_COPPER
            ? VoltcraftGameTestMod.bareCable
            : VoltcraftBlocks.COPPER_BUSBAR;
        context.setBlock(localPos, visual);
        GridManager.get(context.getLevel()).onConductorPlaced(context.getLevel(), context.absolutePos(localPos), type);
    }

    public static void breakCable(GameTestHelper context, BlockPos localPos) {
        context.setBlock(localPos, Blocks.AIR);
        GridManager.get(context.getLevel()).removeCable(context.absolutePos(localPos));
    }

    public static void restoreCable(GameTestHelper context, BlockPos localPos, ConductorType type) {
        setCable(context, localPos, type);
        leads(context);
    }

    public static void setLoadWatts(GameTestHelper context, BlockPos localPos, double watts) {
        var be = context.getLevel().getBlockEntity(context.absolutePos(localPos));
        if (be instanceof CreativeLoadBlockEntity load) {
            if (watts <= 0.0) {
                load.setEnabled(false);
                load.setTargetValue(0.0);
            } else {
                load.setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
                load.setTargetValue(watts);
                load.setEnabled(true);
            }
        }
    }

    public static void addFuel(GameTestHelper context, int ticks) {
        var be = context.getLevel().getBlockEntity(context.absolutePos(GEN_POS));
        if (be instanceof PortableGeneratorBlockEntity gen) {
            gen.addFuel(ticks);
            gen.engine().start();
        }
    }

    public static PortableGeneratorBlockEntity getGen(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(GEN_POS)) instanceof PortableGeneratorBlockEntity gen ? gen : null;
    }

    public static EuConverterBlockEntity getEu(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(EU_POS)) instanceof EuConverterBlockEntity eu ? eu : null;
    }

    public static CreativeLoadBlockEntity getLoad(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(LOAD_POS)) instanceof CreativeLoadBlockEntity load ? load : null;
    }

    public static CreativeLoadBlockEntity getLoad2(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(LOAD2_POS)) instanceof CreativeLoadBlockEntity load ? load : null;
    }

    public static CreativeLoadBlockEntity getLoad3(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(LOAD3_POS)) instanceof CreativeLoadBlockEntity load ? load : null;
    }
}
