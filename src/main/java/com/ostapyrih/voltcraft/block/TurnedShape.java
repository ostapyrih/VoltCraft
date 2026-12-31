package com.ostapyrih.voltcraft.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Outline of a model that is no full cube, for every way its front may look. */
public final class TurnedShape {
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    /** @param boxes each {x1, y1, z1, x2, y2, z2} in pixels of the model whose front looks north */
    public TurnedShape(double[]... boxes) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, switch (facing) {
                    case SOUTH -> Block.box(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
                    case EAST -> Block.box(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
                    case WEST -> Block.box(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
                    default -> Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
                });
            }
            shapes.put(facing, shape.optimize());
        }
    }

    public VoxelShape of(Direction facing) {
        return shapes.get(facing);
    }
}
