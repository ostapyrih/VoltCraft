package com.ostapyrih.voltcraft.block.generation;

import com.mojang.serialization.MapCodec;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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

import java.util.List;

/** A solar panel for the backpack, unfolded on the ground: USB for a phone, and from 50 W on a lead for a power station. */
public class FoldingPanelBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Height of the leaves and of the pocket with the ports, in pixels. */
    public static final double LEAF = 0.6;
    public static final double POCKET = 1.4;

    private final int watts;
    private final double halfWidth;
    private final double halfLength;
    private final VoxelShape alongZ;
    private final VoxelShape alongX;

    /** @param width and length in pixels */
    public FoldingPanelBlock(Properties settings, int watts, double width, double length) {
        super(settings);
        this.watts = watts;
        this.halfWidth = width / 2.0;
        this.halfLength = length / 2.0;
        alongZ = box(8.0 - halfWidth, 0.0, 8.0 - halfLength, 8.0 + halfWidth, 1.0, 8.0 + halfLength);
        alongX = box(8.0 - halfLength, 0.0, 8.0 - halfWidth, 8.0 + halfLength, 1.0, 8.0 + halfWidth);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public int watts() {
        return watts;
    }

    public double halfWidth() {
        return halfWidth;
    }

    public double halfLength() {
        return halfLength;
    }

    /** The smallest one is for USB only. */
    public boolean hasLead() {
        return watts >= 50;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(settings -> new FoldingPanelBlock(settings, watts, 2.0 * halfWidth, 2.0 * halfLength));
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? alongZ : alongX;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FoldingPanelBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof FoldingPanelBlockEntity panel) {
            player.displayClientMessage(panel.status(), true);
        }
        return InteractionResult.sidedSuccess(world.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.solar_panel_folding.usb").withStyle(ChatFormatting.GRAY));
        if (hasLead()) {
            tooltip.add(Component.translatable("block.voltcraft.solar_panel_folding.lead").withStyle(ChatFormatting.GRAY));
        }
    }
}
