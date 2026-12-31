package com.ostapyrih.voltcraft.block.portable;

import com.mojang.serialization.MapCodec;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Power bank or power station; see {@link PortablePower}. */
public class PortablePowerBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final PortablePower model;
    private final VoxelShape alongZ;
    private final VoxelShape alongX;

    public PortablePowerBlock(Properties settings, PortablePower model) {
        super(settings);
        this.model = model;
        double[] a = model.from();
        double[] b = model.to();
        alongZ = box(a[0], a[1], a[2], b[0], b[1], b[2]);
        alongX = box(a[2], a[1], a[0], b[2], b[1], b[0]);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public PortablePower model() {
        return model;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(settings -> new PortablePowerBlock(settings, model));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** All cases are centred in both directions. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? alongZ : alongX;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortablePowerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof PortablePowerBlockEntity power) {
            player.displayClientMessage(power.resetSockets()
                ? net.minecraft.network.chat.Component.translatable("block.voltcraft.portable_power.reset") : power.status(), true);
        }
        return InteractionResult.sidedSuccess(world.isClientSide());
    }
}
