package com.ostapyrih.voltcraft.block.storage;

import com.ostapyrih.voltcraft.api.device.PortReading;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.storage.MainsChargerBlockEntity;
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

/** Plug at the back, plus and minus for the battery at the front. */
public class MainsChargerBlock extends DeviceBlock {
    private static final double NO_CURRENT_AMPS = 0.05;

    public MainsChargerBlock(Properties settings) {
        super(settings);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MainsChargerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof MainsChargerBlockEntity charger) {
            PortReading out = charger.output();
            double percent = 100.0 * charger.charge();
            boolean works = charger.status() == MainsChargerBlockEntity.Status.CHARGING && out.amps() > NO_CURRENT_AMPS
                || charger.status() == MainsChargerBlockEntity.Status.FULL;
            String text = switch (charger.status()) {
                case NO_SUPPLY -> "No 230 V. Sneak and click with an empty hand to take the plug, then click a socket.";
                case NO_BATTERY -> "No battery found. Wire + and - on the front to a battery block.";
                case REVERSED -> "Plus and minus are swapped.";
                case TOO_MANY_VOLTS -> String.format(Locale.ROOT, "Too many batteries in series: it charges up to %.0f V.",
                    MainsChargerBlockEntity.MAX_VOLTS);
                case SHORT_CIRCUIT -> "Short circuit between plus and minus.";
                case FULL -> String.format(Locale.ROOT, "Battery full: %.1f V", out.volts());
                case CHARGING -> out.amps() > NO_CURRENT_AMPS
                    ? String.format(Locale.ROOT, "Charging: %.0f%% | %.1f V, %.1f A, %.0f W", percent, out.volts(), out.amps(), out.watts())
                    : String.format(Locale.ROOT, "The battery takes no current at %.0f%%. LiFePO4 does not charge below 0 C.", percent);
            };
            player.displayClientMessage(Component.literal(text).withStyle(works ? ChatFormatting.AQUA : ChatFormatting.GOLD), false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.CHARGER.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }
}
