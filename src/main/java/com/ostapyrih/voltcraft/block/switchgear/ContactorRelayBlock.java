package com.ostapyrih.voltcraft.block.switchgear;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 100A redstone-driven electromagnetic power contactor relay.
 * Applying redstone power energizes the coil and closes the contact.
 */
public class ContactorRelayBlock extends AbstractGridBlock {

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");


    public ContactorRelayBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(POWERED, false)
            .setValue(CLOSED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED, CLOSED);
    }

    /** Placed next to live redstone the coil pulls in at once, without waiting for an update. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean powered = ctx.getLevel().hasNeighborSignal(ctx.getClickedPos());
        return this.defaultBlockState().setValue(POWERED, powered).setValue(CLOSED, powered);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.CONTACTOR.of(Direction.NORTH);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return state.getValue(CLOSED);
    }

    /**
     * Through-conductor when closed ( {@code canConnect} already returns false while
     * open, so the open state never merges grids).
     */
    @Override
    public boolean isThroughConductor() {
        return true;
    }

    @Override
    protected ConductorType getPlacementConductorType() {
        return ConductorType.HEAVY_COPPER;
    }

    @Override
    protected boolean shouldSeedNode(BlockState state) {
        return state.getValue(CLOSED);
    }

    @Override
    protected void neighborChanged(
        BlockState state,
        Level world,
        BlockPos pos,
        Block sourceBlock,
        BlockPos sourcePos,
        boolean notify
    ) {
        super.neighborChanged(state, world, pos, sourceBlock, sourcePos, notify);
        boolean hasPower = world.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != hasPower) {
            world.setBlock(pos, state.setValue(POWERED, hasPower).setValue(CLOSED, hasPower), Block.UPDATE_ALL);
            VoltcraftSounds.play(world, pos, hasPower ? VoltcraftSounds.CONTACTOR_CLOSE : VoltcraftSounds.CONTACTOR_OPEN);

            updateGridNode(world, pos, hasPower);
        }
    }
}
