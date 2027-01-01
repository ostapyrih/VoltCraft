package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Wall switch with a clock: on and off at set hours. The button under its window switches by hand until the next set hour. */
public class TimerSwitchBlock extends LightSwitchBlock {
    private static final double BUTTON_TOP = -0.09;

    public TimerSwitchBlock(Properties settings) {
        super(settings);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TimerSwitchBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || type != VoltcraftBlockEntityTypes.TIMER_SWITCH ? null
            : (world, pos, blockState, entity) -> ((TimerSwitchBlockEntity) entity).tick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (along(pos, hit.getLocation(), up(state.getValue(FACING))) < BUTTON_TOP) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TimerSwitchBlockEntity timer) {
            Adjustable.open(player, pos, 0, timer.settingsTitle(0));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.timer_switch.hint").withStyle(ChatFormatting.GRAY));
    }
}
