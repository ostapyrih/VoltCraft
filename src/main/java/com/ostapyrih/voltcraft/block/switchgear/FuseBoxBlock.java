package com.ostapyrih.voltcraft.block.switchgear;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import com.ostapyrih.voltcraft.item.tool.FuseCartridgeItem;
import net.minecraft.world.ItemInteractionResult;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.entity.switchgear.FuseBoxBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * It is built empty and takes one {@link FuseCartridgeItem}.
 */
public class FuseBoxBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HAS_FUSE = BooleanProperty.create("has_fuse");
    public static final BooleanProperty BLOWN = BooleanProperty.create("blown");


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
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()).setValue(HAS_FUSE, false);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceOutlines.FUSE.of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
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
            VoltcraftSounds.play(world, pos, VoltcraftSounds.FUSE_BLOW);
            if (world instanceof ServerLevel serverWorld) {
                serverWorld.sendParticles(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    5, 0.1, 0.1, 0.1, 0.02
                );
            }
        }
    }

    /** The cartridge in the box; empty when there is none or it is burnt. */
    public static ItemStack cartridge(Level world, BlockPos pos, BlockState state) {
        if (state.getValue(HAS_FUSE) && !state.getValue(BLOWN) && world.getBlockEntity(pos) instanceof FuseBoxBlockEntity fuse) {
            for (Item item : VoltcraftItems.FUSE_CARTRIDGES) {
                if (((FuseCartridgeItem) item).ratedAmps() == fuse.getRatedAmps()) {
                    return new ItemStack(item);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /** A cartridge in hand goes in, the one before comes out if it is still good. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof FuseCartridgeItem cartridge)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof FuseBoxBlockEntity fuse) {
            giveBack(world, pos, state, player);
            fuse.fitFuse(cartridge.ratedAmps());
            stack.consume(1, player);
            world.setBlock(pos, state.setValue(HAS_FUSE, true).setValue(BLOWN, false), Block.UPDATE_ALL);
            say(world, pos, player, Component.translatable("block.voltcraft.fuse_box.fitted", cartridge.ratedAmps()));
        }
        return ItemInteractionResult.sidedSuccess(world.isClientSide());
    }

    /** An empty hand pulls the cartridge out, which opens the circuit. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(HAS_FUSE)) {
            if (!world.isClientSide()) {
                player.displayClientMessage(Component.translatable("block.voltcraft.fuse_box.empty"), true);
            }
            return InteractionResult.sidedSuccess(world.isClientSide());
        }
        if (!world.isClientSide() && world.getBlockEntity(pos) instanceof FuseBoxBlockEntity fuse) {
            giveBack(world, pos, state, player);
            fuse.pullFuse();
            world.setBlock(pos, state.setValue(HAS_FUSE, false).setValue(BLOWN, false), Block.UPDATE_ALL);
            say(world, pos, player, Component.translatable("block.voltcraft.fuse_box.removed"));
        }
        return InteractionResult.sidedSuccess(world.isClientSide());
    }

    private static void giveBack(Level world, BlockPos pos, BlockState state, Player player) {
        ItemStack old = cartridge(world, pos, state);
        if (!old.isEmpty() && !player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(old);
        }
    }

    private static void say(Level world, BlockPos pos, Player player, Component text) {
        VoltcraftSounds.play(world, pos, VoltcraftSounds.FUSE_INSERT);
        player.displayClientMessage(text, true);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            Block.popResource(level, pos, cartridge(level, pos, state));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
