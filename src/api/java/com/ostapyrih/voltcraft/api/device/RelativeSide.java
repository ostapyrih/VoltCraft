package com.ostapyrih.voltcraft.api.device;

import net.minecraft.core.Direction;

/** Side of a block as seen from the block itself, looking out of its front. */
public enum RelativeSide {
    FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM;

    /** World direction of this side for a block whose front looks to {@code facing}. */
    public Direction resolve(Direction facing) {
        if (facing.getAxis().isVertical()) {
            return switch (this) {
                case FRONT -> facing;
                case BACK -> facing.getOpposite();
                case LEFT -> Direction.WEST;
                case RIGHT -> Direction.EAST;
                case TOP -> Direction.NORTH;
                case BOTTOM -> Direction.SOUTH;
            };
        }
        return switch (this) {
            case FRONT -> facing;
            case BACK -> facing.getOpposite();
            case LEFT -> facing.getCounterClockWise();
            case RIGHT -> facing.getClockWise();
            case TOP -> Direction.UP;
            case BOTTOM -> Direction.DOWN;
        };
    }
}
