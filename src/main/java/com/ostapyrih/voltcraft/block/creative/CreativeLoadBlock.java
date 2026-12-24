package com.ostapyrih.voltcraft.block.creative;

import net.minecraft.world.ItemInteractionResult;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Creative-only electrical load block.
 * Connects directly to the electrical grid, drawing configurable resistance, power, or current.
 * Right-click opens the interactive telemetry and configuration dashboard.
 */
public class CreativeLoadBlock extends AbstractCreativeBlock {

    public CreativeLoadBlock(Properties settings) {
        super(settings);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeLoadBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!world.isClientSide() && isToggleItem(stack)
            && world.getBlockEntity(pos) instanceof CreativeLoadBlockEntity load) {
            // Redstone items toggle load ON/OFF
            load.toggleEnabled();
            sendToggleMessage(player, "[Creative Load] Electrical Load", load.isEnabled());
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, world, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof CreativeLoadBlockEntity load) {
            player.openMenu(load, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
