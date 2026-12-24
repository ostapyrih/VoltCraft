package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wall socket, or the block of outlets of an extension lead, which has a plug instead of wires. */
public class OutletBlock extends FixtureBlock {
    private final int outlets;
    private final int leadLength;

    /** @param leadLength blocks of cord of an extension lead; 0 for a wall socket */
    public OutletBlock(Properties settings, int outlets, int leadLength) {
        super(settings, outlets == 1 ? 10.0 : 14.0, leadLength > 0 ? 6.0 : 10.0, leadLength > 0 ? 3.0 : 2.0);
        this.outlets = outlets;
        this.leadLength = leadLength;
    }

    public int outlets() {
        return outlets;
    }

    public int leadLength() {
        return leadLength;
    }

    public boolean isLead() {
        return leadLength > 0;
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return isLead() ? -1 : core == WireColor.BROWN ? 0 : core == WireColor.BLUE || core == WireColor.EARTH ? 1 : -1;
    }

    /** Offset of an outlet from the middle of the fixture, in blocks to the viewer's right. */
    public double offset(int outlet) {
        return (outlet - (outlets - 1) / 2.0) * (outlets == 4 ? 0.21 : 0.44);
    }

    int outletAt(BlockState state, BlockPos pos, Vec3 hit) {
        double across = along(pos, hit, right(state.getValue(FACING)));
        int nearest = 0;
        for (int i = 1; i < outlets; i++) {
            if (Math.abs(across - offset(i)) < Math.abs(across - offset(nearest))) {
                nearest = i;
            }
        }
        return nearest;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OutletBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof OutletBlockEntity socket) {
            Plugs.useOutlet(serverPlayer, socket, outletAt(state, pos, hit.getLocation()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A new extension lead comes with its plug in the player's hand. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (isLead() && level instanceof ServerLevel && placer instanceof ServerPlayer player) {
            Plugs.take(player, pos);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(isLead() ? "block.voltcraft.extension_lead.hint" : "block.voltcraft.socket.hint",
            leadLength).withStyle(ChatFormatting.GRAY));
    }
}
