package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.BatteryPowered;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A measuring tool on loose cells. Sneak + right-click opens its battery compartment. */
public abstract class InstrumentItem extends Item implements BatteryPowered {
    /** Texts shared by all instruments. */
    protected static final String KEY = "item.voltcraft.multimeter.";
    private final BatteryBaySpec bay;

    protected InstrumentItem(Properties settings, BatteryBaySpec bay) {
        super(settings.stacksTo(1));
        this.bay = bay;
    }

    @Override
    public final BatteryBaySpec batteryBay() {
        return bay;
    }

    /** Why the tool stays dark, or null when its cells last for {@code ticks} more. Creative players need no cells. */
    @Nullable
    protected final Component supplyProblem(Player player, ItemStack tool, int ticks) {
        BatteryBaySpec.Status status = player.getAbilities().instabuild ? BatteryBaySpec.Status.READY : batteryStatus(tool, ticks);
        return status == BatteryBaySpec.Status.READY ? null
            : Component.translatable(KEY + "bay." + status.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED);
    }

    /** Runs for {@code ticks}; false when the cells are spent. Server only. */
    public final boolean run(Player player, ItemStack tool, int ticks) {
        if (supplyProblem(player, tool, ticks) != null) {
            return false;
        }
        if (!player.getAbilities().instabuild) {
            drainBattery(tool, bay.watts(), ticks);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        openBatteryBay(player, hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Runs before the block's own reaction, so the tool reads a device instead of opening its window. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            openBatteryBay(player, context.getHand());
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        return measureAt(stack, context, player);
    }

    /** The player clicked a block without sneaking. */
    protected InteractionResult measureAt(ItemStack stack, UseOnContext context, Player player) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        BatteryBaySpec.Status status = batteryStatus(stack, 1);
        tooltip.add(status == BatteryBaySpec.Status.READY
            ? Component.translatable(KEY + "supply", String.format(Locale.ROOT, "%.2f V", batteryVolts(stack))).withStyle(ChatFormatting.GREEN)
            : Component.translatable(KEY + "bay." + status.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable(getDescriptionId() + ".hint.measure").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(KEY + "hint.bay").withStyle(ChatFormatting.GRAY));
    }
}
