package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Geometry of thin wires, in pixels, for the outline and the model alike. */
public final class WireShapes {
    /** Fixtures are narrower than a block, so a wire goes on into their block space up to the plate. */
    private static final double INTO_FIXTURE = 3.5;
    private static final double LOOSE = 4.0;

    private WireShapes() {
    }

    private static double halfWidth(WireRun run) {
        return run.isMains() ? 1.5 : run.type() == ConductorType.HEAVY_COPPER ? 1.0 : 0.6;
    }

    private static double height(WireRun run) {
        return run.isMains() ? 2.0 : 2.0 * halfWidth(run);
    }

    /** A middle piece and one piece for each end. May reach beyond the block space. */
    public static List<AABB> boxes(WireRun run) {
        List<AABB> out = new ArrayList<>(3);
        double lane = run.isMains() ? 8.0 : run.color().lane();
        out.add(piece(run, null, lane, 0.0));
        Direction loose = null;
        for (WireEnd end : run.ends()) {
            if (end.side() == run.face()) {
                continue;
            }
            boolean first = run.face().get3DDataValue() < end.side().get3DDataValue();
            // At a corner one of the two wires fills the corner and the other stops at it.
            double beyond = switch (end.reach()) {
                case FLAT -> 0.0;
                case INNER -> first ? 0.0 : -height(run);
                case OUTER -> end.partner(net.minecraft.core.BlockPos.ZERO, run.face()).face().get3DDataValue()
                    > run.face().get3DDataValue() ? height(run) : 0.0;
                case BLOCK -> INTO_FIXTURE;
            };
            out.add(piece(run, end.side(), lane, (end.side().getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? 16.0 - lane : lane) + beyond));
            loose = end.side().getOpposite();
        }
        if (run.hasLooseEnd()) {
            if (run.ends().isEmpty()) {
                loose = run.face().getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
                out.add(piece(run, loose.getOpposite(), lane, LOOSE));
            }
            if (loose != null) {
                out.add(piece(run, loose, lane, LOOSE));
            }
        }
        return out;
    }

    private static AABB piece(WireRun run, Direction towards, double lane, double length) {
        double[] min = new double[3];
        double[] max = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int i = axis.ordinal();
            if (axis == run.face().getAxis()) {
                boolean far = run.face().getAxisDirection() == Direction.AxisDirection.POSITIVE;
                min[i] = far ? 16.0 - height(run) : 0.0;
                max[i] = far ? 16.0 : height(run);
            } else {
                min[i] = lane - halfWidth(run);
                max[i] = lane + halfWidth(run);
                if (towards != null && towards.getAxis() == axis) {
                    if (towards.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
                        min[i] = max[i];
                        max[i] = lane + length;
                    } else {
                        max[i] = min[i];
                        min[i] = lane - length;
                    }
                }
            }
        }
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    static VoxelShape shape(List<WireRun> runs) {
        VoxelShape shape = Shapes.empty();
        for (WireRun run : runs) {
            for (AABB box : boxes(run)) {
                AABB inside = box.intersect(new AABB(0.0, 0.0, 0.0, 16.0, 16.0, 16.0));
                shape = Shapes.or(shape, Shapes.box(inside.minX / 16.0, inside.minY / 16.0, inside.minZ / 16.0,
                    inside.maxX / 16.0, inside.maxY / 16.0, inside.maxZ / 16.0));
            }
        }
        return shape;
    }
}
