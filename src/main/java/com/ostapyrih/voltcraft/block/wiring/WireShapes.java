package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import java.util.Map;
import java.util.EnumMap;
import java.util.EnumSet;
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
    private static final double INTO_FIXTURE = 0.5;
    /** The sheath of a mains cable ends this far below the screws. */
    private static final double STRIPPED = 2.2;
    private static final double CORE = 0.6;
    private static final double LOOSE = 4.0;
    /** Where a wire meets the head of a ground rod. */
    private static final Vec3 ROD = new Vec3(8.0, 1.0, 8.0);

    private WireShapes() {
    }

    private static double halfWidth(WireRun run) {
        return run.isMains() ? 1.5 : run.isCable() ? 0.9 : run.type() == ConductorType.COPPER_50 ? 1.2 : run.type() == ConductorType.HEAVY_COPPER ? 0.9 : 0.6;
    }

    private static double height(WireRun run) {
        return run.isMains() ? 2.0 : run.isCable() ? 1.1 : 2.0 * halfWidth(run);
    }

    /** @param core null for the outside of the run itself, else the bare core of a mains cable */
    public record Piece(AABB box, @Nullable WireColor core) {
    }

    /**
     * A wire, the screws its ends are led to, and where it has to reach over to a neighbour that lies elsewhere.
     *
     * @param relief depth of the uneven block below it at each pixel along an axis; empty on a plain face
     * @param gaps from the edge of the block space to the plate of the fixture an end goes to
     * @param beyond how deep the neighbour lies at the edge an end goes over
     */
    public record Laid(WireRun run, Map<Direction, List<Terminals.Screw>> screws, Map<Direction, Integer> reachOver,
                       Map<Direction.Axis, List<Integer>> relief, Map<Direction, Integer> beyond, Map<Direction, Double> gaps) {
        boolean isUneven() {
            return !relief.isEmpty() || !beyond.isEmpty();
        }

        int depth(Direction.Axis axis, int pixel) {
            List<Integer> depths = relief.get(axis);
            int depth = depths == null ? 0 : depths.get(Math.clamp(pixel, 0, 15));
            return depth == Relief.NONE ? 0 : depth;
        }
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
        return new Laid(run, Map.copyOf(out), Map.copyOf(reachOver), relief(level, pos, run), beyond(level, pos, run), gaps(level, pos, run));
    }

    private static Map<Direction, Double> gaps(BlockGetter level, BlockPos pos, WireRun run) {
        Map<Direction, Double> out = new EnumMap<>(Direction.class);
        for (WireEnd end : run.ends()) {
            BlockPos there = pos.relative(end.side());
            if (end.reach() == Reach.BLOCK && level.getBlockState(there).getBlock() instanceof FixtureBlock) {
                var shape = level.getBlockState(there).getShape(level, there);
                Direction.Axis axis = end.side().getAxis();
                out.put(end.side(), 16.0 * (isPositive(end.side()) ? shape.min(axis) : 1.0 - shape.max(axis)));
            }
        }
        return Map.copyOf(out);
    }

    private static Map<Direction.Axis, List<Integer>> relief(BlockGetter level, BlockPos pos, WireRun run) {
        Map<Direction.Axis, List<Integer>> out = new EnumMap<>(Direction.Axis.class);
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != run.face().getAxis()) {
                List<Integer> depths = Relief.along(level, pos, run.face(), axis, run.at(other(axis, run.face().getAxis())));
                if (!depths.isEmpty()) {
                    out.put(axis, depths);
                }
            }
        }
        return Map.copyOf(out);
    }

    private static Map<Direction, Integer> beyond(BlockGetter level, BlockPos pos, WireRun run) {
        Map<Direction, Integer> out = new EnumMap<>(Direction.class);
        for (WireEnd end : run.ends()) {
            if (end.reach() == Reach.FLAT || end.reach() == Reach.INNER) {
                WireEnd.Partner partner = end.partner(pos, run.face());
                Direction back = partner.end().side();
                List<Integer> depths = Relief.along(level, partner.pos(), partner.face(), back.getAxis(),
                    run.at(other(end.side().getAxis(), run.face().getAxis())));
                int depth = depths.isEmpty() ? 0 : depths.get(isPositive(back) ? 15 : 0);
                if (depth > 0 && depth < Relief.NONE) {
                    out.put(end.side(), depth);
                }
            }
        }
        return Map.copyOf(out);
    }

    private static boolean isPositive(Direction direction) {
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE;
    }

    /** Place of the wire that {@code end} meets if it is another one and this wire is the one to bridge it. */
    @Nullable
    private static Integer neighbour(BlockGetter level, BlockPos pos, WireRun run, WireEnd end) {
        WireEnd.Partner partner = end.partner(pos, run.face());
        WireRun other = level.getBlockEntity(partner.pos()) instanceof WireHost host ? host.run(partner.face(), run.laneAt(end)) : null;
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
        if (!run.isCable()) {
            // Slightly different thickness, so crossing wires do not flicker.
            path(out, null, side, 2.0 * w + 0.04 * run.lane(), w, start, first, screws.getFirst().at());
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
        if (laid.isUneven()) {
            return unevenBoxes(laid);
        }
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
                case BLOCK -> laid.screws().containsKey(end.side()) ? 0.0 : laid.gaps().getOrDefault(end.side(), 0.0) + INTO_FIXTURE;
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

    /** A wire that follows the shape of the block below it: down onto each step and up again. */
    private static List<AABB> unevenBoxes(Laid laid) {
        WireRun run = laid.run();
        List<AABB> out = new ArrayList<>();
        Map<Direction, WireEnd> ways = new EnumMap<>(Direction.class);
        for (WireEnd end : run.ends()) {
            if (end.side() != run.face()) {
                ways.put(end.side(), end);
            }
        }
        EnumSet<Direction> loose = EnumSet.noneOf(Direction.class);
        if (run.hasLooseEnd() && ways.size() == 1) {
            loose.add(ways.keySet().iterator().next().getOpposite());
        } else if (run.ends().isEmpty()) {
            Direction side = run.face().getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            loose.addAll(List.of(side, side.getOpposite()));
        }
        EnumSet<Direction> sides = EnumSet.copyOf(loose.isEmpty() && ways.isEmpty() ? EnumSet.of(run.face()) : loose);
        sides.addAll(ways.keySet());
        sides.remove(run.face());
        boolean straight = !sides.isEmpty() && sides.stream().map(Direction::getAxis).distinct().count() == 1;
        if (!straight) {
            Direction.Axis axis = run.face().getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            double w = halfWidth(run);
            int at = run.at(axis);
            out.add(box(run, axis, at - w, at + w, -laid.depth(axis, at), height(run) - laid.depth(axis, at)));
        }
        for (Direction.Axis axis : Direction.Axis.values()) {
            Direction down = Direction.get(Direction.AxisDirection.NEGATIVE, axis);
            Direction up = down.getOpposite();
            if (axis == run.face().getAxis() || !sides.contains(down) && !sides.contains(up)) {
                continue;
            }
            int low = limit(laid, ways.get(down), down);
            int high = limit(laid, ways.get(up), up);
            int at = run.at(axis);
            if (straight) {
                at = Math.clamp(at, low, high);
            } else if (at < low || at > high) {
                low = 0;
                high = 16;
            }
            int from = ways.containsKey(down) ? low : loose.contains(down) ? Math.max(low, at - (int) LOOSE) : at;
            int to = ways.containsKey(up) ? high : loose.contains(up) ? Math.min(high, at + (int) LOOSE) : straight ? at : Math.min(16, at + 1);
            strip(out, laid, axis, from, to, from - past(laid, ways.get(down)), to + past(laid, ways.get(up)));
            finish(out, laid, ways.get(down), low);
            finish(out, laid, ways.get(up), high);
        }
        return out;
    }

    /**
     * How far the wire goes towards {@code side}. Round the edge of a block with a step in it two wires share the step:
     * the one on the floor or ceiling only takes what is on top.
     */
    private static int limit(Laid laid, @Nullable WireEnd end, Direction side) {
        int edge = isPositive(side) ? 16 : 0;
        List<Integer> depths = laid.relief().get(side.getAxis());
        if (end == null || end.reach() != Reach.OUTER || depths == null) {
            return edge;
        }
        int top = depths.stream().min(Integer::compare).orElseThrow();
        boolean takesTop = laid.run().face().get3DDataValue() < side.getOpposite().get3DDataValue();
        for (int i = 0; i < 16; i++) {
            int depth = depths.get(isPositive(side) ? 15 - i : i);
            if (takesTop ? depth == top : depth < Relief.NONE) {
                return isPositive(side) ? 16 - i : i;
            }
        }
        return edge;
    }

    /** Pixels an end goes on beyond its limit, to meet the next wire in the corner. */
    private static double past(Laid laid, @Nullable WireEnd end) {
        if (end == null) {
            return 0.0;
        }
        WireRun run = laid.run();
        return switch (end.reach()) {
            case FLAT, BLOCK -> 0.0;
            case INNER -> laid.beyond().getOrDefault(end.side(), 0)
                - (run.face().get3DDataValue() < end.side().get3DDataValue() ? 0.0 : height(run));
            case OUTER -> end.side().getOpposite().get3DDataValue() > run.face().get3DDataValue() ? height(run) : 0.0;
        };
    }

    /** Pieces from pixel {@code from} to {@code to}, each on its step, and the ones that join them. */
    private static void strip(List<AABB> out, Laid laid, Direction.Axis axis, int from, int to, double first, double last) {
        WireRun run = laid.run();
        double h = height(run);
        int begin = from;
        for (int s = from; s < to; s++) {
            int depth = laid.depth(axis, s);
            boolean ends = s + 1 == to;
            int next = ends ? depth : laid.depth(axis, s + 1);
            if (!ends && next == depth) {
                continue;
            }
            out.add(box(run, axis, begin == from ? first : begin, ends ? last : s + 1, -depth, h - depth));
            if (next != depth) {
                double low = depth > next ? s + 1 - h : s + 1;
                out.add(box(run, axis, low, low + h, -Math.max(depth, next), h - Math.min(depth, next)));
            }
            begin = s + 1;
        }
    }

    /** At the edge: up to a neighbour that lies higher, over to one that lies aside, and into a fixture. */
    private static void finish(List<AABB> out, Laid laid, @Nullable WireEnd end, int limit) {
        if (end == null) {
            return;
        }
        WireRun run = laid.run();
        Direction side = end.side();
        double h = height(run);
        int depth = laid.depth(side.getAxis(), isPositive(side) ? limit - 1 : limit);
        int there = laid.beyond().getOrDefault(side, 0);
        double low = isPositive(side) ? limit - h : limit;
        if ((end.reach() == Reach.FLAT || end.reach() == Reach.BLOCK) && depth > there) {
            out.add(box(run, side.getAxis(), low, low + h, -depth, h - there));
        }
        if (end.reach() == Reach.BLOCK && !laid.screws().containsKey(side)) {
            double into = laid.gaps().getOrDefault(side, 0.0) + INTO_FIXTURE;
            out.add(box(run, side.getAxis(), isPositive(side) ? 16.0 : -into, isPositive(side) ? 16.0 + into : 0.0, 0.0, h));
        }
        Integer over = laid.reachOver().get(side);
        if (over != null) {
            out.add(bridge(run, side, over).move(Vec3.atLowerCornerOf(run.face().getNormal()).scale(depth)));
        }
    }

    /** From {@code a} to {@code b} along {@code axis}, between two heights above the face of the block space. */
    private static AABB box(WireRun run, Direction.Axis axis, double a, double b, double low, double high) {
        double w = halfWidth(run);
        Direction.Axis up = run.face().getAxis();
        Direction.Axis across = other(axis, up);
        boolean far = isPositive(run.face());
        Vec3 min = Vec3.ZERO.with(axis, a).with(across, run.at(across) - w).with(up, far ? 16.0 - high : low);
        Vec3 max = Vec3.ZERO.with(axis, b).with(across, run.at(across) + w).with(up, far ? 16.0 - low : high);
        return new AABB(min, max);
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
                if (run.isUneven()) {
                    // On a step it lies in the space of the block that holds it.
                    AABB room = new AABB(0.0, 0.0, 0.0, 16.0, 16.0, 16.0).expandTowards(Vec3.atLowerCornerOf(run.run().face().getNormal()).scale(16.0));
                    if (box.intersects(room)) {
                        AABB step = box.intersect(room);
                        shape = Shapes.or(shape, Shapes.create(new AABB(step.getMinPosition().scale(1.0 / 16.0), step.getMaxPosition().scale(1.0 / 16.0))));
                    }
                    continue;
                }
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
