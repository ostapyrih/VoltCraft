package com.ostapyrih.voltcraft.block.storage;

import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.storage.CapacitorBankBlockEntity;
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

/** Electrolytic capacitors across a DC line. Plus at the back, minus at the front. */
public class CapacitorBankBlock extends DeviceBlock {
    public CapacitorBankBlock(Properties settings) {
        super(settings);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CapacitorBankBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (world.getBlockEntity(pos) instanceof CapacitorBankBlockEntity bank && !world.isClientSide()) {
            if (bank.getElectricalDevice().input().isLatched()) {
                bank.getElectricalDevice().input().reset();
            }
            PortReading reading = bank.getElectricalDevice().input().reading();
            boolean works = bank.capacitanceFarads() > 0.0;
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT, works
                    ? "Capacitors 100 mF | %.1f V DC | ripple %.2f%%" : "Capacitors 100 mF | not smoothing: %3$s",
                reading.volts(), reading.waveform().ripple() * 100.0,
                reading.status().name().toLowerCase(Locale.ROOT).replace('_', ' ')))
                .withStyle(works ? ChatFormatting.AQUA : ChatFormatting.GRAY), false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.CANS.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }
}
