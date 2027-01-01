package com.ostapyrih.voltcraft.item;

import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.block.wiring.Plugs;
import com.ostapyrih.voltcraft.device.PowerAdapter;
import java.util.List;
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

/** 230 V in, 5 to 24 V out: goes into an outlet and takes the cord of a device. */
public class AdapterItem extends Item {
    private final PowerAdapter.Kind kind;

    public AdapterItem(PowerAdapter.Kind kind, Properties settings) {
        super(settings);
        this.kind = kind;
    }

    public PowerAdapter.Kind kind() {
        return kind;
    }

    public static Item of(PowerAdapter.Kind kind) {
        return switch (kind) {
            case USB -> VoltcraftItems.ADAPTER_USB;
            case DC_9 -> VoltcraftItems.ADAPTER_DC_9;
            case DC_12 -> VoltcraftItems.ADAPTER_DC_12;
            case DC_16 -> VoltcraftItems.ADAPTER_DC_16;
            case DC_18 -> VoltcraftItems.ADAPTER_DC_18;
            case DC_21 -> VoltcraftItems.ADAPTER_DC_21;
            case DC_24 -> VoltcraftItems.ADAPTER_DC_24;
            case USB_C -> VoltcraftItems.ADAPTER_USB_C;
            case USB_SOCKET, USB_SOCKET_DC -> throw new IllegalArgumentException(kind + " is part of a socket");
        };
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        int outlet = OutletBank.outletAt(level, pos, context.getClickedFace(), context.getClickLocation());
        if (outlet < 0) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            Plugs.useAdapter(player, stack, kind, pos, outlet);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.voltcraft.adapter.hint", CordItem.of(kind.plug()).getDescription()).withStyle(ChatFormatting.GRAY));
    }
}
