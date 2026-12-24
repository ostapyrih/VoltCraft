package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The head of a sectional earth rod. Every further section drives it one block deeper into the soil below. */
public class GroundRodBlock extends Block {
    public static final int MAX_DEPTH = 8;
    /** Shallower rods stand in soil that dries out and do not count. */
    public static final int MIN_DEPTH = 3;
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 1, MAX_DEPTH);
    private static final VoxelShape SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 7.0, 10.0);
    private static final double ROD_DIAMETER_M = 0.016;
    private static final double WET_SAND_OHM_M = 100.0;

    public GroundRodBlock(Properties settings) {
        super(settings);
        registerDefaultState(stateDefinition.any().setValue(DEPTH, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DEPTH);
    }

    /** Resistivity in ohm metres, usual values for earthing design; 0 for what a rod cannot be driven into. */
    private static double resistivity(BlockGetter level, BlockPos pos) {
        BlockState soil = level.getBlockState(pos);
        if (soil.is(Blocks.CLAY) || soil.is(Blocks.MUD) || soil.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            return 40.0;
        }
        if (soil.is(BlockTags.DIRT) || soil.is(Blocks.FARMLAND) || soil.is(Blocks.DIRT_PATH)) {
            return 100.0;
        }
        if (soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.SOUL_SAND) || soil.is(Blocks.SOUL_SOIL)) {
            return Earthing.touchesWater(level, pos) ? WET_SAND_OHM_M : 1000.0;
        }
        return 0.0;
    }

    /** Sections that stand in soil, from the top down. */
    public static int depth(BlockGetter level, BlockPos pos, BlockState state) {
        int depth = 0;
        while (depth < state.getValue(DEPTH) && resistivity(level, pos.below(depth + 1)) > 0.0) {
            depth++;
        }
        return depth;
    }

    /** Resistance to the mass of earth by Dwight's formula for a vertical rod; infinite for one that is too short. */
    public static double ohms(BlockGetter level, BlockPos pos, BlockState state) {
        int depth = depth(level, pos, state);
        if (depth < MIN_DEPTH) {
            return Double.POSITIVE_INFINITY;
        }
        double metresPerResistivity = 0.0;
        for (int i = 1; i <= depth; i++) {
            metresPerResistivity += 1.0 / resistivity(level, pos.below(i));
        }
        return (Math.log(8.0 * depth / ROD_DIAMETER_M) - 1.0) / (2.0 * Math.PI * metresPerResistivity);
    }

    /** One section deeper; false when it is at its full length or hits rock. */
    public static boolean drive(Level level, BlockPos pos, BlockState state) {
        int depth = state.getValue(DEPTH);
        if (depth == MAX_DEPTH || resistivity(level, pos.below(depth + 1)) == 0.0) {
            return false;
        }
        level.setBlock(pos, state.setValue(DEPTH, depth + 1), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.4F, 1.5F);
        return true;
    }

    private static void tell(Player player, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        double ohms = ohms(level, pos, state);
        player.displayClientMessage(ohms < Double.POSITIVE_INFINITY
            ? Component.translatable("block.voltcraft.ground_rod.ohms", depth(level, pos, state), String.format(Locale.ROOT, "%.0f", ohms))
                .withStyle(ChatFormatting.GREEN)
            : Component.translatable("block.voltcraft.ground_rod.shallow", depth(level, pos, state), MIN_DEPTH)
                .withStyle(ChatFormatting.GOLD), true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(asItem())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel) {
            if (drive(level, pos, state)) {
                stack.consume(1, player);
                tell(player, level, pos);
            } else {
                player.displayClientMessage(Component.translatable("block.voltcraft.ground_rod.stuck").withStyle(ChatFormatting.GOLD), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            tell(player, level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return resistivity(level, pos.below()) > 0.0;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState next, LevelAccessor level, BlockPos pos, BlockPos nextPos) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
            : super.updateShape(state, side, next, level, pos, nextPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** All sections come out again. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this, state.getValue(DEPTH)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.ground_rod.hint", MIN_DEPTH).withStyle(ChatFormatting.GRAY));
    }
}
