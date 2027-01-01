package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Distribution panel of a house. The supply comes in at the top through the main breaker; the left, lower
 * and right edge are three groups, each behind a breaker of its own.
 */
public class PanelBlock extends FixtureBlock {
    /** Main breaker first, then the groups from left to right. True while closed. */
    public static final List<BooleanProperty> BREAKERS = List.of(BooleanProperty.create("main"),
        BooleanProperty.create("group_1"), BooleanProperty.create("group_2"), BooleanProperty.create("group_3"));
    static final int SUPPLY = 0;
    static final int NEUTRAL = 1;
    static final int BUS = 2;
    /** Node of the first group; the others follow. */
    static final int GROUPS = 3;

    public PanelBlock(Properties settings) {
        super(settings, 14.0, 14.0, 4.0);
        BlockState state = defaultBlockState();
        for (BooleanProperty breaker : BREAKERS) {
            state = state.setValue(breaker, true);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        BREAKERS.forEach(builder::add);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getClickedFace().getAxis().isVertical() ? null : super.getStateForPlacement(context);
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return node(state, side, core);
    }

    /** Supply at the top, a group at each other edge. */
    static int node(BlockState state, Direction side, WireColor core) {
        if (core == WireColor.BLUE || core == WireColor.EARTH) {
            return NEUTRAL;
        }
        if (core != WireColor.BROWN) {
            return -1;
        }
        Direction right = right(state.getValue(FACING));
        return side == Direction.UP ? SUPPLY : side == right.getOpposite() ? GROUPS : side == Direction.DOWN ? GROUPS + 1 : GROUPS + 2;
    }

    /** Breaker under a point of the front: the main one is in the upper half. */
    public static int breakerAt(BlockState state, BlockPos pos, Vec3 hit) {
        if (along(pos, hit, Direction.UP) > 0.02) {
            return 0;
        }
        double across = along(pos, hit, right(state.getValue(FACING)));
        return across < -0.14 ? 1 : across < 0.14 ? 2 : 3;
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        int breaker = hit != null ? breakerAt(state, pos, hit) : 0;
        return new int[]{breaker == 0 ? SUPPLY : GROUPS + breaker - 1, NEUTRAL};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PanelBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return ModularPanelBlock.replace(stack, state, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide())
            : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            BooleanProperty breaker = BREAKERS.get(breakerAt(state, pos, hit.getLocation()));
            level.setBlock(pos, state.cycle(breaker), Block.UPDATE_ALL);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.BREAKER_SWITCH);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
