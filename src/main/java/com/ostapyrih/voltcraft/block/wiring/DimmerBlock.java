package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.List;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Wall dimmer: the upper edge makes the lamp brighter, the lower one darker, the middle switches it. */
public class DimmerBlock extends FixtureBlock {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;
    /** Tenths of the full power. */
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 10);
    static final int LINE_A = 0;
    static final int NEUTRAL = 1;
    static final int LINE_B = 2;
    private static final double EDGE = 0.09;

    public DimmerBlock(Properties settings) {
        super(settings, 10.0, 10.0, 2.0);
        registerDefaultState(defaultBlockState().setValue(ON, false).setValue(LEVEL, 10));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(ON, LEVEL));
    }

    @Override
    public List<WireColor> clamps() {
        return List.of(WireColor.BROWN, WireColor.BLACK, WireColor.BLUE);
    }

    @Override
    public Component clampName(WireColor clamp) {
        return clamp == WireColor.BLUE ? super.clampName(clamp) : Component.translatable("voltcraft.clamp.line_" + (clamp == WireColor.BROWN ? 1 : 2));
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return switch (core) {
            case BROWN -> LINE_A;
            case BLACK -> LINE_B;
            case BLUE -> NEUTRAL;
            default -> -1;
        };
    }

    /** Of two cables one brings the current and the other takes it on; which is which it finds out by itself. */
    @Override
    protected int cableContact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return core == WireColor.BROWN ? side == sides.stream().min(java.util.Comparator.naturalOrder()).orElse(side) ? LINE_A : LINE_B
            : core == WireColor.BLUE ? NEUTRAL : -1;
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        boolean second = hit != null && clampAt(state, pos, hit) == WireColor.BLACK;
        return second ? new int[]{LINE_B, NEUTRAL, LINE_A, NEUTRAL} : new int[]{LINE_A, NEUTRAL, LINE_B, NEUTRAL};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DimmerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            double up = along(pos, hit.getLocation(), up(state.getValue(FACING)));
            BlockState next = Math.abs(up) < EDGE ? state.cycle(ON)
                : state.setValue(LEVEL, Math.clamp(state.getValue(LEVEL) + (up > 0.0 ? 1 : -1), 1, 10)).setValue(ON, true);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.WALL_SWITCH);
            player.displayClientMessage(next.getValue(ON) ? Component.translatable("voltcraft.dimmer.level", next.getValue(LEVEL) * 10)
                : Component.translatable("voltcraft.dimmer.off"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.dimmer.hint", (int) DimmerBlockEntity.MAX_WATTS).withStyle(ChatFormatting.GRAY));
    }
}
