package com.ostapyrih.voltcraft.block.switchgear;

import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 6-sided internal terminal junction block that routes cables cleanly.
 */
public class JunctionBoxBlock extends AbstractGridBlock {

    private static final VoxelShape BOX_SHAPE = Block.box(2.0, 2.0, 2.0, 14.0, 14.0, 14.0);

    public JunctionBoxBlock(Properties settings) {
        super(settings);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return BOX_SHAPE;
    }

    @Override
    public boolean isThroughConductor() {
        return true;
    }

    @Override
    protected boolean shouldSeedNode(BlockState state) {
        return true;
    }
}
