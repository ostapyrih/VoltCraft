package com.ostapyrih.voltcraft.block.wiring;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A wall socket that shows what its plug takes. A click on the window sets the count back to zero. */
public class MeterSocketBlock extends OutletBlock {
    /** Pixels of the window above the middle and of the socket below it. */
    public static final double WINDOW = 4.6;
    private static final double RISE = -2.0;
    private static final double WINDOW_BOTTOM = 2.4 / 16.0;

    public MeterSocketBlock(Properties settings) {
        super(settings, 14.0, 2.0, false);
    }

    @Override
    public double rise() {
        return RISE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MeterSocketBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (along(pos, hit.getLocation(), up(state.getValue(FACING))) < WINDOW_BOTTOM) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MeterSocketBlockEntity socket) {
            socket.reset();
            player.displayClientMessage(Component.translatable("voltcraft.meter_socket.reset"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.socket_meter.hint").withStyle(ChatFormatting.GRAY));
    }
}
