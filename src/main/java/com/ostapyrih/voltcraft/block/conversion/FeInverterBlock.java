package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.conversion.FeInverterBlockEntity;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Energy bridge from FE to 230 V: L and N at the back, two sockets in the front, FE on the other sides. */
public class FeInverterBlock extends DeviceBlock {
    public FeInverterBlock(Properties settings) {
        super(settings);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FeInverterBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (OutletBank.use(world, pos, player, hit)) {
            return InteractionResult.SUCCESS;
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof FeInverterBlockEntity bridge) {
            if (bridge.getElectricalDevice().output().isLatched()) {
                String cause = bridge.getElectricalDevice() instanceof DeviceAdapter adapter && adapter.isShorted()
                    ? "a short circuit." : "another source out of step with this one.";
                bridge.getElectricalDevice().output().reset();
                player.displayClientMessage(Component.literal("Output breaker closed. It had tripped on " + cause).withStyle(ChatFormatting.GOLD), false);
            } else {
                player.displayClientMessage(Component.literal(bridge.describeState())
                    .withStyle(bridge.isOn() ? ChatFormatting.GREEN : ChatFormatting.GRAY), false);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.FE_BRIDGE.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }
}
