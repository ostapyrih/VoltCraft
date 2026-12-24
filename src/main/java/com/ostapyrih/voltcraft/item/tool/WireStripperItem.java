package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.block.wiring.WireLaying;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Cuts and joins the ends of wires already laid. Its handles are insulated. */
public class WireStripperItem extends Item {
    private static final String KEY = "item.voltcraft.wire_stripper_pliers.";

    public WireStripperItem(Properties settings) {
        super(settings.durability(500));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !(level.getBlockEntity(pos) instanceof WiringBlockEntity wiring) || wiring.runs().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world) {
            WireRun run = wiring.runAt(context.getClickLocation());
            Direction side = WireLaying.sideAt(run, pos, context.getClickLocation());
            WireLaying.Turned turned = WireLaying.turnEnd(world, pos, run, side);
            player.displayClientMessage(Component.translatable(KEY + turned.name().toLowerCase(Locale.ROOT))
                .withStyle(turned == WireLaying.Turned.CUT || turned == WireLaying.Turned.JOINED ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
            if (turned == WireLaying.Turned.CUT || turned == WireLaying.Turned.JOINED) {
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.6F, 1.4F);
                context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(KEY + "hint").withStyle(ChatFormatting.GRAY));
    }
}
