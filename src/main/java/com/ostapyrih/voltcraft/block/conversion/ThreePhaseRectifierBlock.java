package com.ostapyrih.voltcraft.block.conversion;

import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.conversion.ThreePhaseRectifierBlockEntity;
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

import java.util.Locale;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Six diodes. Lines at the back, left and right, plus at the front, minus on top; the neutral below may stay open. */
public class ThreePhaseRectifierBlock extends DeviceBlock {
    public ThreePhaseRectifierBlock(Properties settings) {
        super(settings);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThreePhaseRectifierBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (world.getBlockEntity(pos) instanceof ThreePhaseRectifierBlockEntity rectifier && !world.isClientSide()) {
            if (rectifier.getElectricalDevice().output().isLatched()) {
                rectifier.getElectricalDevice().output().reset();
                player.displayClientMessage(Component.literal("Output breaker closed. It had tripped on a short circuit.")
                    .withStyle(ChatFormatting.GOLD), false);
                return InteractionResult.SUCCESS;
            }
            PortReading in = rectifier.getElectricalDevice().input().reading();
            PortReading out = rectifier.getElectricalDevice().output().reading();
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                "Input: 3 x %.0f V AC, %s | Output: %.0f V DC, %.1f A, %.0f W", in.volts(),
                rectifier.missesLine() ? "a line is missing" : "all lines live", out.volts(), out.amps(), out.watts()))
                .withStyle(rectifier.missesLine() ? ChatFormatting.GOLD : ChatFormatting.AQUA), false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.HEAT_SINK.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }
}
