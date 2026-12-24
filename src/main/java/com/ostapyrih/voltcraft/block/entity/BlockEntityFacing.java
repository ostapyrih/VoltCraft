package com.ostapyrih.voltcraft.block.entity;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Shared, fail-safe lookup of a block entity's facing for terminal resolution.
 */
public final class BlockEntityFacing {

    private BlockEntityFacing() {
    }

    /**
     * Reads {@code facing} from the block entity's cached state, falling back to
     * {@link Direction#NORTH} when the state is missing, lacks the property, or cannot be
     * read (e.g. a block entity constructed outside a world in unit tests).
     */
    public static Direction readOrNorth(BlockEntity blockEntity, EnumProperty<Direction> facing) {
        try {
            BlockState cached = blockEntity.getBlockState();
            if (cached != null && cached.hasProperty(facing)) {
                Direction direction = cached.getValue(facing);
                if (direction != null) {
                    return direction;
                }
            }
        } catch (Exception ignored) {
            // Fall through to NORTH.
        }
        return Direction.NORTH;
    }
}
