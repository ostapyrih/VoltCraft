package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.grid.AmbientTemperature;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Temperatures of the electrical blocks around a point.
 *
 * @param airC of everything else
 */
public record ThermalImage(float airC, List<Spot> spots) {
    private static final int REACH = 10;
    private static final int REACH_UP = 6;
    /** The colour scale covers at least this many degrees. */
    private static final float MIN_SPAN = 20.0F;
    /** Newest image of this client's player. */
    private static volatile ThermalImage shown = new ThermalImage(20.0F, List.of());

    public record Spot(BlockPos pos, float celsius) {
    }

    public static ThermalImage shown() {
        return shown;
    }

    public static void show(ThermalImage image) {
        shown = image;
    }

    public static ThermalImage take(ServerLevel world, BlockPos eye) {
        GridManager grid = GridManager.get(world);
        List<Spot> spots = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(eye.offset(-REACH, -REACH_UP, -REACH), eye.offset(REACH, REACH_UP, REACH))) {
            if (!world.isLoaded(pos)) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            BlockEntity entity = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
            double celsius = entity != null ? ofEntity(grid, entity)
                : state.getBlock() instanceof AbstractGridBlock ? ofNode(grid, pos) : Double.NaN;
            if (!Double.isNaN(celsius)) {
                spots.add(new Spot(pos.immutable(), (float) celsius));
            }
        }
        return new ThermalImage((float) AmbientTemperature.now(world, eye), List.copyOf(spots));
    }

    private static double ofEntity(GridManager grid, BlockEntity entity) {
        if (!(entity instanceof WiringBlockEntity wiring)) {
            KernelAttachedBlock device = GridDevices.of(entity);
            return device != null ? device.getTemperatureCelsius() : Double.NaN;
        }
        double hottest = Double.NaN;
        for (WireRun run : wiring.runs()) {
            for (var core : run.cores()) {
                double celsius = ofNode(grid, WireNodes.run(wiring.getBlockPos(), run, core));
                hottest = Double.isNaN(hottest) || celsius > hottest ? celsius : hottest;
            }
        }
        return hottest;
    }

    private static double ofNode(GridManager grid, BlockPos node) {
        PointReading reading = grid.readingAt(node);
        return reading != null ? reading.temperatureC() : Double.NaN;
    }

    public float hottest() {
        float hottest = airC;
        for (Spot spot : spots) {
            hottest = Math.max(hottest, spot.celsius());
        }
        return hottest;
    }

    /** Top of the colour scale. */
    public float scaleTop() {
        return Math.max(airC + MIN_SPAN, hottest());
    }

    /** Colour as 0xRRGGBB: blue at air temperature over violet, red and yellow to white. */
    public int color(float celsius) {
        int[] scale = {0x1A1466, 0x7A1C9C, 0xD8364E, 0xF58A1F, 0xFFE14D, 0xFFFFFF};
        float at = Math.max(0.0F, Math.min(1.0F, (celsius - airC) / (scaleTop() - airC))) * (scale.length - 1);
        int from = Math.min(scale.length - 2, (int) at);
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = scale[from] >> shift & 0xFF;
            int b = scale[from + 1] >> shift & 0xFF;
            color |= Math.round(a + (b - a) * (at - from)) << shift;
        }
        return color;
    }
}
