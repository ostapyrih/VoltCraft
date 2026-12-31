package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** How far below the face of a block space the block behind it really begins: stairs, slabs, paths, carpets. */
final class Relief {
    /** Nothing there at all, down to the far side of the block. */
    static final int NONE = 16;
    /** Between the pixels, so that a sample is never right on an edge. */
    private static final double BETWEEN = 0.01;

    private Relief() {
    }

    private static boolean isPlain(BlockGetter level, BlockPos support, Direction face, BlockState state, VoxelShape shape) {
        return state.getBlock() instanceof AbstractGridBlock || Block.isFaceFull(shape, face.getOpposite())
            || GridDevices.of(level.getBlockEntity(support)) != null;
    }

    /** Depth {@code s} pixels along one axis of the face and {@code line} pixels along the other. */
    private static int depth(VoxelShape shape, Direction face, Direction.Axis along, double s, double line) {
        Direction.Axis up = face.getAxis();
        // VoxelShape asks for the two other axes in the order x, y, z, x.
        boolean first = (up.ordinal() + 1) % 3 == along.ordinal();
        double a = (first ? s : line) / 16.0;
        double b = (first ? line : s) / 16.0;
        double depth = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.min(up, a, b) : 1.0 - shape.max(up, a, b);
        return depth >= 1.0 ? NONE : Math.max(0, (int) Math.round(depth * 16.0));
    }

    /**
     * Depth at each of the 16 pixels along {@code along}, {@code line} pixels across; empty where the face is plain.
     */
    static List<Integer> along(BlockGetter level, BlockPos pos, Direction face, Direction.Axis along, int line) {
        BlockPos support = pos.relative(face);
        BlockState state = level.getBlockState(support);
        VoxelShape shape = state.getShape(level, support);
        if (shape.isEmpty() || isPlain(level, support, face, state, shape)) {
            return List.of();
        }
        List<Integer> out = new ArrayList<>(16);
        for (int s = 0; s < 16; s++) {
            out.add(depth(shape, face, along, s + 0.5, line + BETWEEN));
        }
        return List.copyOf(out);
    }

    /** Whether a wire can be fixed to the uneven side of a block: half of it is there, or all of one edge. */
    static boolean holds(BlockGetter level, BlockPos pos, Direction face) {
        BlockPos support = pos.relative(face);
        BlockState state = level.getBlockState(support);
        VoxelShape shape = state.getShape(level, support);
        if (shape.isEmpty() || state.canBeReplaced() || state.getCollisionShape(level, support).isEmpty() && !(state.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)) {
            return false;
        }
        Direction.Axis along = face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        boolean[][] solid = new boolean[4][4];
        int count = 0;
        boolean edge = false;
        double[] places = {0.5, 5.5, 10.5, 15.5};
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                solid[i][j] = depth(shape, face, along, places[i], places[j]) < NONE;
                count += solid[i][j] ? 1 : 0;
            }
        }
        for (int e : new int[]{0, 3}) {
            edge |= solid[e][0] && solid[e][1] && solid[e][2] && solid[e][3] || solid[0][e] && solid[1][e] && solid[2][e] && solid[3][e];
        }
        return count >= 8 || edge;
    }
}
