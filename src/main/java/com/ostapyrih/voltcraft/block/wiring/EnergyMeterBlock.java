package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Household energy meter: the supply comes in at the top, the house hangs on the other edges. */
public class EnergyMeterBlock extends FixtureBlock {
    /** How far it stands out from the wall, in pixels. */
    public static final int DEPTH = 5;
    static final int SUPPLY = 0;
    static final int NEUTRAL = 1;
    static final int HOUSE = 2;

    public EnergyMeterBlock(Properties settings) {
        super(settings, 10.0, 14.0, DEPTH);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getClickedFace().getAxis().isVertical() ? null : super.getStateForPlacement(context);
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        if (core == WireColor.BLUE || core == WireColor.EARTH) {
            return NEUTRAL;
        }
        return core != WireColor.BROWN ? -1 : side == Direction.UP ? SUPPLY : HOUSE;
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        return new int[]{hit == null || along(pos, hit, Direction.UP) > 0.0 ? SUPPLY : HOUSE, NEUTRAL};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyMeterBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyMeterBlockEntity meter) {
            player.displayClientMessage(Component.translatable("block.voltcraft.energy_meter.reading",
                kilowattHours(meter.wattHours()), String.format(Locale.ROOT, "%.0f", meter.watts())), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("block.voltcraft.energy_meter.hint").withStyle(ChatFormatting.GRAY));
        Double wattHours = stack.get(VoltcraftDataComponents.METERED_WATT_HOURS);
        if (wattHours != null) {
            lines.add(Component.translatable("block.voltcraft.energy_meter.total", kilowattHours(wattHours)).withStyle(ChatFormatting.GRAY));
        }
    }

    private static String kilowattHours(double wattHours) {
        return String.format(Locale.ROOT, "%.2f", wattHours / 1000.0);
    }
}
