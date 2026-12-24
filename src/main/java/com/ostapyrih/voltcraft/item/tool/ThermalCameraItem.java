package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.CellSize;
import com.ostapyrih.voltcraft.network.ThermalImagePayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** While the button is held, electrical blocks in view take the colour of their temperature. */
public class ThermalCameraItem extends InstrumentItem {
    /** A FLIR E4 runs 4 hours on 9.4 Wh. */
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.LI_ION_18650, 1, 2.35, 3.0);
    private static final int IMAGE_TICKS = 10;

    public ThermalCameraItem(Properties settings) {
        super(settings, BAY);
    }

    @Override
    protected InteractionResult measureAt(ItemStack stack, UseOnContext context, Player player) {
        return use(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        ItemStack stack = player.getItemInHand(hand);
        Component problem = supplyProblem(player, stack, IMAGE_TICKS);
        if (problem != null) {
            player.displayClientMessage(problem, true);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
        if (!(entity instanceof ServerPlayer player) || (getUseDuration(stack, entity) - left) % IMAGE_TICKS != 0) {
            return;
        }
        if (run(player, stack, IMAGE_TICKS)) {
            PacketDistributor.sendToPlayer(player, new ThermalImagePayload(ThermalImage.take(player.serverLevel(), player.blockPosition())));
        } else {
            player.displayClientMessage(supplyProblem(player, stack, IMAGE_TICKS), true);
            player.stopUsingItem();
        }
    }
}
