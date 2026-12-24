package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import java.util.Map;
import java.util.EnumMap;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import com.ostapyrih.voltcraft.simulation.wire.WireEnd.Reach;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.Terminals;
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
    /** The sheath of a mains cable ends this far below the screws. */
    private static final double STRIPPED = 2.2;
    private static final double CORE = 0.6;
    private static final double LOOSE = 4.0;
    /** Where a wire meets the head of a ground rod. */
    private static final Vec3 ROD = new Vec3(8.0, 1.0, 8.0);

    private WireShapes() {
    }

    private static double halfWidth(WireRun run) {
        return run.isMains() ? 1.5 : run.type() == ConductorType.HEAVY_COPPER ? 1.0 : 0.6;
    }

    private static double height(WireRun run) {
        return run.isMains() ? 2.0 : 2.0 * halfWidth(run);
    }

    /** @param core null for the outside of the run itself, else the bare core of a mains cable */
    public record Piece(AABB box, @Nullable WireColor core) {
    }

    /** A wire, the screws its ends are led to, and where it has to reach over to a neighbour that lies elsewhere. */
    public record Laid(WireRun run, Map<Direction, List<Terminals.Screw>> screws, Map<Direction, Integer> reachOver) {
    }

    public static Laid laid(BlockGetter level, BlockPos pos, WireRun run) {
        Map<Direction, List<Terminals.Screw>> out = new EnumMap<>(Direction.class);
        Map<Direction, Integer> reachOver = new EnumMap<>(Direction.class);
        for (WireEnd end : run.ends()) {
            if (end.reach() != Reach.BLOCK) {
                Integer there = neighbour(level, pos, run, end);
                if (there != null) {
                    reachOver.put(end.side(), there);
                }
                continue;
            }
            if (Earthing.isEarth(run)) {
                if (end.reach() == Reach.BLOCK && level.getBlockState(pos.relative(end.side())).getBlock() instanceof GroundRodBlock) {
                    out.put(end.side(), List.of(new Terminals.Screw(WireColor.EARTH, ROD.add(Vec3.atLowerCornerOf(end.side().getNormal()).scale(16.0)))));
                }
                continue;
            }
            BlockEntity entity = end.reach() == Reach.BLOCK ? level.getBlockEntity(pos.relative(end.side())) : null;
            KernelAttachedBlock device = entity instanceof WireHost ? null : GridDevices.of(entity);
            List<Terminals.Screw> screws = device != null ? Terminals.screwsFor(level, device, pos, end.side(), run) : List.of();
            if (!screws.isEmpty()) {
                out.put(end.side(), screws);
            }
        }
        return new Laid(run, Map.copyOf(out), Map.copyOf(reachOver));
    }

    /** Place of the wire that {@code end} meets if it is another one and this wire is the one to bridge it. */
    @Nullable
    private static Integer neighbour(BlockGetter level, BlockPos pos, WireRun run, WireEnd end) {
        WireEnd.Partner partner = end.partner(pos, run.face());
        WireRun other = level.getBlockEntity(partner.pos()) instanceof WireHost host ? host.run(partner.face(), run.lane()) : null;
        if (other == null) {
            return null;
        }
        int order = pos.equals(partner.pos()) ? run.face().compareTo(partner.face()) : pos.compareTo(partner.pos());
        int there = other.at(other(end.side().getAxis(), run.face().getAxis()));
        return order < 0 && there != run.at(other(end.side().getAxis(), run.face().getAxis())) ? there : null;
    }

    /** May reach beyond the block space. */
    public static List<Piece> pieces(Laid laid) {
        List<Piece> out = new ArrayList<>();
        boxes(laid).forEach(box -> out.add(new Piece(box, null)));
        laid.screws().forEach((side, screws) -> lead(out, laid.run(), side, screws));
        return out;
    }

    /** From where the wire lies, along the face of the device to below the screw, and up to it. */
    private static void lead(List<Piece> out, WireRun run, Direction side, List<Terminals.Screw> screws) {
        Direction.Axis up = run.face().getAxis();
        double w = halfWidth(run);
        double[] start = {run.at(Direction.Axis.X), run.at(Direction.Axis.Y), run.at(Direction.Axis.Z)};
        Direction.Axis first;
        if (side == run.face()) {
            first = side.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        } else {
            start[up.ordinal()] = run.face().getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0 - w : w;
            first = other(side.getAxis(), up);
        }
        if (!run.isMains()) {
            // Slightly different thickness, so crossing wires do not flicker.
            path(out, null, side, 2.0 * w + 0.04 * run.color().ordinal(), w, start, first, screws.getFirst().at());
            return;
        }
        Vec3 middle = Vec3.ZERO;
        for (Terminals.Screw screw : screws) {
            middle = middle.add(screw.at().scale(1.0 / screws.size()));
        }
        Vec3 stripped = side.getAxis().isVertical() ? middle : new Vec3(middle.x, Math.max(w, middle.y - STRIPPED), middle.z);
        double plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0 : 0.0;
        path(out, null, side, height(run), w, start, first, stripped.with(side.getAxis(), plane));
        double[] from = {stripped.x, stripped.y, stripped.z};
        Direction.Axis across = side.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        for (Terminals.Screw screw : screws) {
            path(out, screw.core(), side, 2.0 * CORE, CORE, from, across, screw.at());
        }
    }

    private static Direction.Axis other(Direction.Axis a, Direction.Axis b) {
        return Direction.Axis.values()[3 - a.ordinal() - b.ordinal()];
    }

    /** Along {@code first}, then along the other axis of the face, then onto the lid if the screw is there. */
    private static void path(List<Piece> out, @Nullable WireColor core, Direction side, double thickness, double w,
                             double[] start, Direction.Axis first, Vec3 screw) {
        int s = side.getAxis().ordinal();
        int a = first.ordinal();
        int b = 3 - s - a;
        double[] end = {screw.x, screw.y, screw.z};
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double plane = positive ? 16.0 : 0.0;
        boolean onLid = Math.abs(end[s] - plane) > 0.01;
        if (onLid) {
            end[Direction.Axis.Y.ordinal()] += w;
        }
        double[] corner = start.clone();
        corner[a] = end[a];
        double[][] line = {start, corner, end};
        for (int i = 0; i < 2; i++) {
            double[] min = new double[3];
            double[] max = new double[3];
            for (int k = 0; k < 3; k++) {
                min[k] = Math.min(line[i][k], line[i + 1][k]) - w;
                max[k] = Math.max(line[i][k], line[i + 1][k]) + w;
            }
            min[s] = positive ? plane - thickness : plane;
            max[s] = positive ? plane : plane + thickness;
            out.add(new Piece(new AABB(min[0], min[1], min[2], max[0], max[1], max[2]), core));
        }
        if (onLid) {
            double[] min = {screw.x - w, screw.y, screw.z - w};
            double[] max = {screw.x + w, screw.y + 2.0 * w, screw.z + w};
            min[s] = positive ? plane : end[s];
            max[s] = positive ? end[s] : plane;
            out.add(new Piece(new AABB(min[0], min[1], min[2], max[0], max[1], max[2]), core));
        }
    }

    /** A middle piece and one piece for each end. */
    private static List<AABB> boxes(Laid laid) {
        WireRun run = laid.run();
        List<AABB> out = new ArrayList<>(3);
        out.add(piece(run, null, 0.0));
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
                case BLOCK -> laid.screws().containsKey(end.side()) ? 0.0 : INTO_FIXTURE;
            };
            int from = run.at(end.side().getAxis());
            out.add(piece(run, end.side(), (end.side().getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0 - from : from) + beyond));
            Integer there = laid.reachOver().get(end.side());
            if (there != null) {
                out.add(bridge(run, end.side(), there));
            }
            loose = end.side().getOpposite();
        }
        if (run.hasLooseEnd()) {
            if (run.ends().isEmpty()) {
                loose = run.face().getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
                out.add(piece(run, loose.getOpposite(), LOOSE));
            }
            if (loose != null) {
                out.add(piece(run, loose, LOOSE));
            }
        }
        return out;
    }

    /** Along the edge of the block space to where the neighbour lies. */
    private static AABB bridge(WireRun run, Direction side, int there) {
        AABB own = piece(run, null, 0.0);
        Direction.Axis across = other(side.getAxis(), run.face().getAxis());
        double w = halfWidth(run);
        double edge = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0 - w : w;
        double here = run.at(across);
        Vec3 min = new Vec3(own.minX, own.minY, own.minZ).with(side.getAxis(), edge - w).with(across, Math.min(here, there) - w);
        Vec3 max = new Vec3(own.maxX, own.maxY, own.maxZ).with(side.getAxis(), edge + w).with(across, Math.max(here, there) + w);
        return new AABB(min, max);
    }

    private static AABB piece(WireRun run, @Nullable Direction towards, double length) {
        double[] min = new double[3];
        double[] max = new double[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int i = axis.ordinal();
            if (axis == run.face().getAxis()) {
                boolean far = run.face().getAxisDirection() == Direction.AxisDirection.POSITIVE;
                min[i] = far ? 16.0 - height(run) : 0.0;
                max[i] = far ? 16.0 : height(run);
            } else {
                double lane = run.at(axis);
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

    static VoxelShape shape(List<Laid> runs) {
        VoxelShape shape = Shapes.empty();
        for (Laid run : runs) {
            for (Piece piece : pieces(run)) {
                AABB box = piece.box();
                if (box.minX >= 16.0 || box.minY >= 16.0 || box.minZ >= 16.0 || box.maxX <= 0.0 || box.maxY <= 0.0 || box.maxZ <= 0.0) {
                    continue; // On the lid of the device.
                }
                AABB inside = box.intersect(new AABB(0.0, 0.0, 0.0, 16.0, 16.0, 16.0));
                shape = Shapes.or(shape, Shapes.box(inside.minX / 16.0, inside.minY / 16.0, inside.minZ / 16.0,
                    inside.maxX / 16.0, inside.maxY / 16.0, inside.maxZ / 16.0));
            }
        }
        return shape;
    }
}
