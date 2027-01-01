package com.ostapyrih.voltcraft.block.wiring;


import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.core.Direction;
import com.ostapyrih.voltcraft.item.WireItem;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Thin wires along the walls, floor and ceiling of one block space: several to a block, each a circuit of its own. */
public class WiringBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final int TOUCH_TICKS = 5;
    private static final VoxelShape EMPTY_SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 1.0, 10.0);

    public WiringBlock(Properties settings) {
        super(settings);
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState next, LevelAccessor level, BlockPos pos, BlockPos nextPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, side, next, level, pos, nextPos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WiringBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        return wiring != null && !wiring.runs().isEmpty() ? wiring.shape() : EMPTY_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (level instanceof ServerLevel world) {
            WireLaying.neighborChanged(world, pos, from);
        }
    }

    /** The bare end of a live wire is as bad to walk into as a bare cable. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        WiringBlockEntity wiring = level instanceof ServerLevel && entity instanceof LivingEntity ? WireLaying.at(level, pos) : null;
        if (wiring == null || (level.getGameTime() + entity.getId()) % TOUCH_TICKS != 0) {
            return;
        }
        for (WireRun run : wiring.runs()) {
            if (run.hasLooseEnd() && WireShapes.pieces(WireShapes.laid(level, pos, run)).stream()
                .anyMatch(piece -> piece.box().move(pos).inflate(0.02).intersects(entity.getBoundingBox()))
                && ShockHazard.touchLooseEnd((ServerLevel) level, pos, run, (LivingEntity) entity)) {
                return;
            }
        }
    }

    /** Takes only the wire the player looks at. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        if (wiring == null || wiring.runs().size() < 2) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        if (level instanceof ServerLevel world) {
            HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
            WireRun run = wiring.runAt(hit instanceof BlockHitResult block && block.getBlockPos().equals(pos) ? hit.getLocation() : null);
            WireLaying.remove(world, pos, run, !player.isCreative());
        }
        return false;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof WiringBlockEntity wiring
            ? wiring.runs().stream().map(WireItem::stackOf).toList() : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        WiringBlockEntity wiring = WireLaying.at(level, pos);
        WireRun run = wiring != null ? wiring.runAt(target.getLocation()) : null;
        return run != null ? WireItem.stackOf(run) : ItemStack.EMPTY;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (level instanceof ServerLevel world && !state.is(next.getBlock())) {
            WiringBlockEntity wiring = WireLaying.at(level, pos);
            if (wiring != null) {
                wiring.runs().forEach(run -> WireLaying.loosenPartners(world, pos, run));
            }
            GridManager.get(world).removeWireHost(pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
