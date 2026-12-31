package com.ostapyrih.voltcraft.block.generation;

import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.generation.HandCrankGeneratorBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.ostapyrih.voltcraft.block.TurnedShape;
import com.ostapyrih.voltcraft.block.entity.generation.Motion;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 100W Manual Hand-Crank DC Dynamo.
 * Players right-click to spin the internal flywheel, converting player hunger/exhaustion into DC electrical power.
 */
public class HandCrankGeneratorBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final MapCodec<HandCrankGeneratorBlock> CODEC = simpleCodec(HandCrankGeneratorBlock::new);

    /** Middle of the crank's axle, and the length of its arm, in pixels of the model. */
    public static final Vec3 AXLE = new Vec3(4.0, 6.3, 8.5);
    public static final double ARM = 3.2;
    private static final TurnedShape SHAPE = new TurnedShape(new double[]{3.5, 0, 4.5, 12.5, 9.6, 16}, new double[]{1.2, 3, 5, 3.5, 9.6, 12});

    public HandCrankGeneratorBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof HandCrankGeneratorBlockEntity crank) {
                crank.crank();
                Motion.send(world, crank);
                // Add minor exhaustion to player (cranking requires physical work)
                player.causeFoodExhaustion(0.3f);
                VoltcraftSounds.play(world, pos, VoltcraftSounds.HAND_CRANK);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HandCrankGeneratorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide()) return null;
        return (w, pos, st, be) -> {
            if (be instanceof HandCrankGeneratorBlockEntity crank && w instanceof ServerLevel sw) {
                crank.tick(sw);
            }
        };
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return GridDevices.hasTerminal(world, pos, side);
    }

    @Override
    public boolean isThroughConductor() {
        return false;
    }
}
