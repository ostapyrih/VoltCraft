package com.ostapyrih.voltcraft.block.creative;

import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Shared base for the creative test source and sink blocks: horizontal facing,
 * through-conductor grid behaviour, and the redstone-item ON/OFF toggle.
 *
 * <p>No ticker: no per-block tick work. Grid participation is discovered
 * centrally by the grid manager.
 */
public abstract class AbstractCreativeBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    protected AbstractCreativeBlock(Properties settings) {
        super(settings);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** Two terminals: front (-) and back (+). */
    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    /**
     * Creative test devices join adjacent cable grids in either placement order, so
     * they stay through-conductors (as before the consolidation).
     */
    @Override
    public boolean isThroughConductor() {
        return true;
    }

    @Override
    protected ConductorType getPlacementConductorType() {
        return ConductorType.HEAVY_COPPER;
    }

    /** Redstone items (dust, lever, torch, block) toggle a creative device ON/OFF. */
    protected static boolean isToggleItem(ItemStack stack) {
        return stack.is(Items.REDSTONE) || stack.is(Items.LEVER)
            || stack.is(Items.REDSTONE_TORCH) || stack.is(Items.REDSTONE_BLOCK);
    }

    /** Sends the action-bar ON/OFF message shown after a toggle. */
    protected static void sendToggleMessage(Player player, String prefix, boolean enabled) {
        player.displayClientMessage(Component.literal(String.format("%s: %s",
            prefix, enabled ? "ENABLED (ON)" : "DISABLED (OFF)"))
            .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED), true);
    }
}
