package com.ostapyrih.voltcraft.block.switchgear;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Resettable thermal-magnetic circuit breaker block.
 * Its block entity sits in series between the front and back cables, measures the current
 * and trips on overcurrent ({@code BreakerElement}); right-click resets it.
 * {@link #TRIPPED} mirrors the block entity's latch for rendering.
 */
public class CircuitBreakerBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty TRIPPED = BooleanProperty.create("tripped");


    public CircuitBreakerBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(TRIPPED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TRIPPED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return (state.is(VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER) ? DeviceOutlines.RESIDUAL_BREAKER : DeviceOutlines.BREAKER).of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    /** Series device: cables attach only at its two terminals (front and back). */
    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CircuitBreakerBlockEntity(pos, state);
    }

    /** Called by the block entity after it latched a trip: updates the blockstate and plays the clack. */
    public void showTrip(Level world, BlockPos pos, BlockState state) {
        if (!state.getValue(TRIPPED)) {
            world.setBlock(pos, state.setValue(TRIPPED, true), Block.UPDATE_ALL);
            VoltcraftSounds.play(world, pos, VoltcraftSounds.BREAKER_TRIP);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(TRIPPED)) {
            return InteractionResult.PASS;
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof CircuitBreakerBlockEntity breaker) {
            breaker.reset();
            world.setBlock(pos, state.setValue(TRIPPED, false), Block.UPDATE_ALL);
            VoltcraftSounds.play(world, pos, VoltcraftSounds.BREAKER_SWITCH);
        }
        return InteractionResult.SUCCESS;
    }
}
