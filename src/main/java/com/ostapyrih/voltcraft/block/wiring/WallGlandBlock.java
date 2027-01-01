package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * Takes wires through a wall without a hole in it: two caps, one on each side, placed and removed together. Each cap
 * is a junction box; the same clamps of both are one conductor.
 */
public class WallGlandBlock extends WireBoxBlock {
    /** Thickest wall in blocks. */
    public static final int MAX_WALL = 4;

    public WallGlandBlock(Properties settings) {
        super(settings, true);
    }

    /** Where the other cap goes; null when the wall is too thick, hollow or something stands behind it. */
    @Nullable
    private static BlockPos behind(LevelReader level, BlockPos pos, Direction facing) {
        for (int k = 1; k <= MAX_WALL + 1; k++) {
            BlockPos next = pos.relative(facing.getOpposite(), k);
            BlockState state = level.getBlockState(next);
            if (state.canBeReplaced()) {
                return k > 1 && !level.isOutsideBuildHeight(next) ? next : null;
            }
            if (!state.isFaceSturdy(level, next, facing, SupportType.CENTER) || !state.isFaceSturdy(level, next, facing.getOpposite(), SupportType.CENTER)) {
                return null;
            }
        }
        return null;
    }

    /** The other cap; null when it is gone or not loaded. */
    @Nullable
    private static BlockPos partner(BlockGetter level, BlockPos pos, Direction facing) {
        for (int k = 2; k <= MAX_WALL + 1; k++) {
            BlockPos next = pos.relative(facing.getOpposite(), k);
            BlockState state = level.getBlockState(next);
            if (state.getBlock() instanceof WallGlandBlock) {
                return state.getValue(FACING) == facing.getOpposite() ? next : null;
            }
        }
        return null;
    }

    /** The cap that the wires of the one at {@code pos} go on to; null if there is no such cap at {@code pos} or behind it. */
    @Nullable
    public static WireHost otherSide(BlockPos pos, Function<BlockPos, WireHost> hosts) {
        WireHost host = hosts.apply(pos);
        Direction into = host != null && host.leadsThroughWall() ? host.fixtureFace() : null;
        for (int k = 2; into != null && k <= MAX_WALL + 1; k++) {
            WireHost other = hosts.apply(pos.relative(into, k));
            if (other != null && other.leadsThroughWall()) {
                return other.fixtureFace() == into.getOpposite() ? other : null;
            }
        }
        return null;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state != null && behind(context.getLevel(), context.getClickedPos(), state.getValue(FACING)) == null) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
                context.getPlayer().displayClientMessage(Component.translatable("block.voltcraft.wall_gland.blocked", MAX_WALL)
                    .withStyle(ChatFormatting.GOLD), true);
            }
            return null;
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        Direction facing = state.getValue(FACING);
        BlockPos other = level.isClientSide() ? null : behind(level, pos, facing);
        if (other != null) {
            level.setBlockAndUpdate(other, defaultBlockState().setValue(FACING, facing.getOpposite()));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (!level.isClientSide() && !state.is(next.getBlock())) {
            BlockPos other = partner(level, pos, state.getValue(FACING));
            if (other != null) {
                level.removeBlock(other, false);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.wall_gland.hint", MAX_WALL).withStyle(ChatFormatting.GRAY));
    }
}
