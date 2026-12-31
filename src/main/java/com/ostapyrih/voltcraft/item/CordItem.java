package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** A mains cord or USB cable: click a device and a socket, in either order. Pulling it out gives it back. */
public class CordItem extends Item {
    private final PlugType type;

    public CordItem(PlugType type, Properties settings) {
        super(settings);
        this.type = type;
    }

    public PlugType type() {
        return type;
    }

    public static Item of(PlugType type) {
        return switch (type) {
            case EURO -> VoltcraftItems.CORD_EURO;
            case SCHUKO -> VoltcraftItems.CORD_SCHUKO;
            case CEE_16 -> VoltcraftItems.CORD_CEE_16;
            case CEE_32 -> VoltcraftItems.CORD_CEE_32;
            case USB -> VoltcraftItems.CORD_USB;
            case USB_C -> VoltcraftItems.CORD_USB_C;
            case DC_12 -> VoltcraftItems.CORD_DC_12;
            case DC_24 -> VoltcraftItems.CORD_DC_24;
            case SOLAR -> VoltcraftItems.CORD_SOLAR;
        };
    }

    /** Before the block's own click, so that a device with a window does not open it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        int outlet = OutletBank.outletAt(level, pos, context.getClickedFace(), context.getClickLocation());
        if (outlet < 0 && !OutletBank.hasPlug(level, pos)) {
            return InteractionResult.PASS;
        }
        // Beside an outlet for something else there may be the inlet this cord is for.
        if (outlet >= 0 && OutletBank.cordsFor(level, pos).contains(type) && !OutletBank.takes(level, pos, outlet, type)) {
            outlet = -1;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            Plugs.useCord(player, stack, type, pos, outlet);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.voltcraft.cord.rating", number(type.maxAmps()),
            number(ConductorType.cordOf(type).getMaxAmpacity())).withStyle(ChatFormatting.GRAY));
        if (!type.isEarthed() && !type.isDc()) {
            tooltip.add(Component.translatable("item.voltcraft.cord.no_earth").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(type.isDc() ? "item.voltcraft.cord.hint_dc" : "item.voltcraft.cord.hint", OutletBank.DEVICE_CORD).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Integer.toString((int) value) : Double.toString(value);
    }
}
