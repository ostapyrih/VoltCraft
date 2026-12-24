package com.ostapyrih.voltcraft.block.switchgear;

import net.minecraft.world.ItemInteractionResult;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.switchgear.FuseBoxBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Sacrificial cartridge fuse enclosure block.
 * Its block entity sits in series between the front and back cables and blows when
 * sustained current exceeds the rating ({@code FuseElement}). {@link #BLOWN} mirrors
 * the block entity's latch for rendering.
 * Right-clicking with Fuse Alloy Ingot replaces the blown fuse.
 */
public class FuseBoxBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HAS_FUSE = BooleanProperty.create("has_fuse");
    public static final BooleanProperty BLOWN = BooleanProperty.create("blown");

    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 8.0, 13.0);

    public FuseBoxBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(HAS_FUSE, true)
            .setValue(BLOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_FUSE, BLOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Series device: cables attach only at its two terminals (front and back). */
    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuseBoxBlockEntity(pos, state);
    }

    /** Called by the block entity after the element burnt through: blockstate, sound, smoke. */
    public void showBlow(Level world, BlockPos pos, BlockState state) {
        if (state.getValue(HAS_FUSE) && !state.getValue(BLOWN)) {
            world.setBlock(pos, state.setValue(BLOWN, true), Block.UPDATE_ALL);
            world.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.8f, 1.6f);
            if (world instanceof ServerLevel serverWorld) {
                serverWorld.sendParticles(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    5, 0.1, 0.1, 0.1, 0.02
                );
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level world,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    ) {
        if (stack.is(VoltcraftItems.FUSE_ALLOY_INGOT) && (!state.getValue(HAS_FUSE) || state.getValue(BLOWN))) {
            if (world.isClientSide()) {
                return ItemInteractionResult.SUCCESS;
            }
            if (!(world.getBlockEntity(pos) instanceof FuseBoxBlockEntity fuse)) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            fuse.replaceFuse();
            world.setBlock(pos, state.setValue(HAS_FUSE, true).setValue(BLOWN, false), Block.UPDATE_ALL);
            world.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 1.0f, 1.5f);
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
