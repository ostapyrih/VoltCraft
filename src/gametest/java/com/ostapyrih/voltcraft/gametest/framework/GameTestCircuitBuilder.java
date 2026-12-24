package com.ostapyrih.voltcraft.gametest.framework;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.conversion.AbstractPowerConverterBlock;
import com.ostapyrih.voltcraft.block.creative.CreativeLoadBlock;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.ChargeControllerBlockEntity;
import com.ostapyrih.voltcraft.block.entity.generation.SolarPanelBlockEntity;
import com.ostapyrih.voltcraft.block.entity.storage.BatteryBlockEntity;
import com.ostapyrih.voltcraft.block.generation.SolarPanelBlock;
import com.ostapyrih.voltcraft.block.storage.BatteryBlock;
import com.ostapyrih.voltcraft.simulation.creative.CreativeLoadLogic;
import com.ostapyrih.voltcraft.simulation.electrical.BatteryElement;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * Reusable test circuit builder for GameTests.
 * Constructs and manipulates a complete Solar -> MPPT -> Battery -> Load circuit
 * within an 8x8x8 GameTest structure boundary.
 */
public class GameTestCircuitBuilder {

    public static final BlockPos SOLAR_POS = new BlockPos(1, 1, 1);
    public static final BlockPos MPPT_POS = new BlockPos(2, 1, 3);
    public static final BlockPos BATTERY_POS = new BlockPos(0, 1, 6);
    public static final BlockPos LOAD_POS = new BlockPos(5, 1, 6);

    // Key cable positions for fault injection:
    // Plus runs south in column x=2, then along row z=7; minus runs down column x=0, hops the x=2 gap at
    // y=2/y=3 and goes on east at y=1. The two nets are nowhere 6-adjacent.
    public static final BlockPos SOLAR_PLUS_CABLE = new BlockPos(1, 1, 2);
    public static final BlockPos SOLAR_MINUS_CABLE = new BlockPos(4, 1, 2);
    public static final BlockPos MPPT_OUT_PLUS = new BlockPos(2, 1, 5);
    public static final BlockPos MPPT_OUT_MINUS = new BlockPos(0, 1, 4);
    public static final BlockPos BATTERY_PLUS_CABLE = new BlockPos(0, 1, 7);
    public static final BlockPos BATTERY_MINUS_CABLE = new BlockPos(0, 1, 4);
    public static final BlockPos LOAD_PLUS_CABLE = new BlockPos(5, 1, 7);
    public static final BlockPos LOAD_MINUS_CABLE = new BlockPos(5, 1, 5);
    public static final BlockPos BUS_MID_PLUS = new BlockPos(4, 1, 7);
    public static final BlockPos BUS_MID_MINUS = new BlockPos(4, 1, 5);

    public static void buildCircuit(GameTestHelper context) {
        ServerLevel world = context.getLevel();
        world.setDayTime(6000);
        world.setWeatherParameters(0, 100000, false, false);

        BlockPos absSolar = context.absolutePos(SOLAR_POS);
        for (int y = absSolar.getY() + 1; y <= 320; y++) {
            world.setBlock(new BlockPos(absSolar.getX(), y, absSolar.getZ()), Blocks.AIR.defaultBlockState(), 2);
        }

        // Lay stone floor at Y=0
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlock(new BlockPos(x, 0, z), Blocks.SMOOTH_STONE);
                for (int y = 1; y < 8; y++) {
                    context.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }

        // 1. Solar Panel at (1, 1, 1) facing NORTH
        context.setBlock(SOLAR_POS, VoltcraftBlocks.SOLAR_PANEL_MONOCRYSTALLINE.defaultBlockState()
            .setValue(SolarPanelBlock.FACING, Direction.NORTH));

        // 2. MPPT at (2, 1, 3) facing SOUTH
        context.setBlock(MPPT_POS, VoltcraftBlocks.CHARGE_CONTROLLER_MPPT.defaultBlockState()
            .setValue(AbstractPowerConverterBlock.FACING, Direction.SOUTH));
        if (getMppt(context) != null) {
            getMppt(context).setTargetOutputVoltage(12.0);
        }

        // 3. Battery at (0, 1, 6) facing NORTH (kept clear of the MPPT output
        // terminals: (2,1,4)/(2,1,5) adjacency used to short the bus)
        context.setBlock(BATTERY_POS, VoltcraftBlocks.BATTERY_BLOCK_LEAD_ACID.defaultBlockState()
            .setValue(BatteryBlock.FACING, Direction.NORTH));

        // 4. Creative Load at (5, 1, 6) facing NORTH
        context.setBlock(LOAD_POS, VoltcraftBlocks.CREATIVE_LOAD.defaultBlockState()
            .setValue(CreativeLoadBlock.FACING, Direction.NORTH));
        if (getLoad(context) != null) {
            getLoad(context).setMode(CreativeLoadLogic.LoadMode.CONSTANT_POWER);
            getLoad(context).setTargetValue(0.0);
            getLoad(context).setEnabled(false);
        }

        // Cables:
        // A. Solar(+) at (1, 1, 2), a thin wire from there to the MPPT
        setCable(context, SOLAR_PLUS_CABLE, ConductorType.HEAVY_COPPER);

        // B. Solar(-) -> MPPT In(-) along z=0 to (4, 1, 2), a thin wire from there
        setCable(context, new BlockPos(1, 1, 0), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(2, 1, 0), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(3, 1, 0), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(4, 1, 0), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(4, 1, 1), ConductorType.HEAVY_COPPER);
        setCable(context, SOLAR_MINUS_CABLE, ConductorType.HEAVY_COPPER);
        leads(context);

        // C. MPPT Out(-) -> Bat(-) and Load(-), minus net (verified clean:
        // nowhere 6-adjacent to the plus net below).
        // thin wire to (0,1,4) -> (0,1,5)=Bat(-) -> hop the x=2 gap
        // at y=2/y=3 -> (4,2,5) -> (4,1,5) -> (5,1,5)=Load(-).
        setCable(context, MPPT_OUT_MINUS, ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(0, 1, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(0, 2, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(1, 2, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(1, 3, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(2, 3, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(3, 3, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(4, 3, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(4, 2, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(4, 1, 5), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(5, 1, 5), ConductorType.HEAVY_COPPER);

        // D. MPPT Out(+) -> Bat(+) and Load(+), plus net.
        // thin wire to (2,1,5) -> (2,1,6) -> (2,1,7) -> row z=7 (0..5,1,7)
        // with Bat(+) at (0,1,7) and Load(+) at (5,1,7). (2,1,5) stays
        // cable-free of the minus net (gap): its only minus neighbor cells
        // are air, so no branch forms.
        setCable(context, MPPT_OUT_PLUS, ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(2, 1, 6), ConductorType.HEAVY_COPPER);
        setCable(context, new BlockPos(2, 1, 7), ConductorType.HEAVY_COPPER);
        for (int x = 0; x <= 5; x++) {
            if (x != 2) {
                setCable(context, new BlockPos(x, 1, 7), ConductorType.HEAVY_COPPER);
            }
        }

        GridManager grids = GridManager.get(context.getLevel());
        for (BlockPos p : new BlockPos[]{SOLAR_POS, MPPT_POS, BATTERY_POS, LOAD_POS}) {
            var be = context.getLevel().getBlockEntity(context.absolutePos(p));
            if (be instanceof com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock kab) {
                grids.putAttachedBlock(kab);
            }
        }
        grids.markTopologyDirty();
    }

    /** The screws of the MPPT: input pair behind it at (2,1,2), output pair in front at (2,1,4). */
    private static void leads(GameTestHelper context) {
        ConductorType type = ConductorType.HEAVY_COPPER;
        TestWires.lead(context, type, MPPT_POS, 0, new BlockPos(2, 1, 2), SOLAR_PLUS_CABLE);
        TestWires.lead(context, type, MPPT_POS, 1, new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), SOLAR_MINUS_CABLE);
        TestWires.lead(context, type, MPPT_POS, 2, new BlockPos(2, 1, 4), MPPT_OUT_PLUS);
        TestWires.lead(context, type, MPPT_POS, 3, new BlockPos(2, 1, 4), new BlockPos(1, 1, 4), MPPT_OUT_MINUS);
    }

    public static void setCable(GameTestHelper context, BlockPos localPos, ConductorType type) {
        context.setBlock(localPos, VoltcraftBlocks.COPPER_BUSBAR);
        GridManager.get(context.getLevel()).onConductorPlaced(context.getLevel(), context.absolutePos(localPos), type);
    }

    public static void breakCable(GameTestHelper context, BlockPos localPos) {
        context.setBlock(localPos, Blocks.AIR);
        GridManager.get(context.getLevel()).removeCable(context.absolutePos(localPos));
    }

    public static void restoreCable(GameTestHelper context, BlockPos localPos) {
        setCable(context, localPos, ConductorType.HEAVY_COPPER);
        leads(context);
    }

    /** Idempotent attached-block registration (safe to retry until the BE materializes). */
    public static void registerAttached(GameTestHelper context, BlockPos localPos) {
        var be = context.getLevel().getBlockEntity(context.absolutePos(localPos));
        if (be instanceof com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock kab) {
            GridManager.get(context.getLevel()).putAttachedBlock(kab);
        }
    }

    public static void setBatterySoc(GameTestHelper context, double soc) {
        BatteryBlockEntity bat = getBattery(context);
        if (bat != null) {
            double[] s = bat.getStateArray();
            s[BatteryElement.STATE_SOC] = Math.max(0.0, Math.min(1.0, soc));
            bat.setStateArray(s);
        }
    }

    public static void setLoad(GameTestHelper context, double watts) {        CreativeLoadBlockEntity load = getLoad(context);
        if (load != null) {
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

    public static SolarPanelBlockEntity getSolar(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(SOLAR_POS)) instanceof SolarPanelBlockEntity sp ? sp : null;
    }

    public static ChargeControllerBlockEntity getMppt(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(MPPT_POS)) instanceof ChargeControllerBlockEntity cc ? cc : null;
    }

    public static BatteryBlockEntity getBattery(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(BATTERY_POS)) instanceof BatteryBlockEntity bb ? bb : null;
    }

    public static CreativeLoadBlockEntity getLoad(GameTestHelper context) {
        return context.getLevel().getBlockEntity(context.absolutePos(LOAD_POS)) instanceof CreativeLoadBlockEntity cl ? cl : null;
    }
}
