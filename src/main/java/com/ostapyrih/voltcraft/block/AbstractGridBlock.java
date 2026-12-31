package com.ostapyrih.voltcraft.block;

import com.ostapyrih.voltcraft.block.IElectricalConnectable;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Base for every block that participates in the electrical graph (panels, batteries,
 * converters, cables, switchgear). Handles grid registration lifecycle once so subclasses
 * only describe shape, connection sides, and conductor type.
 *
 * <p>Extends plain {@link Block} (not {@code BlockWithEntity}) so passive blocks without
 * block entities (cables, busbars, switches) need no codec or entity boilerplate.
 * Blocks with entities implement {@link EntityBlock} via this base, which
 * returns {@code null} by default.
 */
public abstract class AbstractGridBlock extends Block implements IElectricalConnectable, EntityBlock {

    protected AbstractGridBlock(Properties settings) {
        super(settings);
    }

    /** Default: connect on all sides. Override to restrict (e.g. solar panels exclude UP). */
    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return true;
    }

    /** Default: endpoint, not a pass-through. Override {@code true} for cables and busbars. */
    @Override
    public boolean isThroughConductor() {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int parameter) {
        super.triggerEvent(state, level, pos, id, parameter);
        BlockEntity device = level.getBlockEntity(pos);
        return device != null && device.triggerEvent(id, parameter);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    protected void onPlace(BlockState state, Level world, BlockPos pos, BlockState oldState, boolean notify) {
        super.onPlace(state, world, pos, oldState, notify);
        if (!world.isClientSide() && shouldSeedNode(state)
            && (!(oldState.getBlock() instanceof AbstractGridBlock old) || old != this
                || getOpenFaces(state) != getOpenFaces(oldState))) {
            GridManager.get((ServerLevel) world).onConductorPlaced(
                (ServerLevel) world, pos, getPlacementConductorType());
        }
        if (!world.isClientSide() && world instanceof ServerLevel sw) {
            sw.scheduleTick(pos, this, 1);
            BlockEntity be = sw.getBlockEntity(pos);
            if (be instanceof KernelAttachedBlock kab) {
                GridManager.get(sw).putAttachedBlock(kab);
            }
        }
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.setPlacedBy(world, pos, state, placer, itemStack);
        if (!world.isClientSide() && world instanceof ServerLevel sw) {
            BlockEntity be = sw.getBlockEntity(pos);
            if (be instanceof KernelAttachedBlock kab) {
                GridManager.get(sw).putAttachedBlock(kab);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        super.tick(state, world, pos, random);
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof KernelAttachedBlock kab) {
            GridManager.get(world).putAttachedBlock(kab);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (level instanceof ServerLevel world && !state.is(newState.getBlock())) {
            OutletBank.dropCords(world, pos);
            if (shouldSeedNode(state)) {
                GridManager.get(world).onConductorRemoved(world, pos);
            }
            // Detach only when the block itself goes away: a same-block state change
            // (breaker trip, fuse blow) keeps its block entity attached to the kernel.
            // A safe no-op when no block entity was registered.
            GridManager.get(world).removeAttachedBlock(pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /**
     * Whether this state holds a grid node. Only passive conductors (cables, busbars,
     * junction boxes) and closed switchgear hold a node at pos. Devices with attached block
     * entities (batteries, generators, loads, converters) communicate solely via their
     * external terminals; seeding a node at their center would short their own terminals.
     */
    protected boolean shouldSeedNode(BlockState state) {
        return false;
    }

    /** Conductor type of the grid node held at this block's position, or null when there is none. */
    @Nullable
    public final ConductorType getNodeConductorType(BlockState state) {
        return shouldSeedNode(state) ? getPlacementConductorType() : null;
    }

    /** All six faces open: see {@link #getOpenFaces}. */
    public static final int ALL_FACES = 0b111111;

    /** Faces this block's grid node conducts through, as bits {@code 1 << Direction.get3DDataValue()}. */
    public int getOpenFaces(BlockState state) {
        return ALL_FACES;
    }

    /**
     * Conductor type used when a cable block reports its placement to the island index.
     * Only the thermal spec and ampacity matter for a block's own node; the graph edges
     * between adjacent blocks are derived from adjacency at island rebuild.
     * Override to use a heavier gauge.
     */
    protected ConductorType getPlacementConductorType() {
        return ConductorType.INSULATED_COPPER;
    }

    /**
     * Re-seeds ({@code connected}) or removes this block's grid node after a switching
     * operation such as a breaker trip or a knife-switch flip. No-op on the client.
     */
    protected void updateGridNode(Level world, BlockPos pos, boolean connected) {
        if (world instanceof ServerLevel serverWorld) {
            GridManager grid = GridManager.get(serverWorld);
            if (connected) {
                grid.onConductorPlaced(serverWorld, pos, getPlacementConductorType());
            } else {
                grid.onConductorRemoved(serverWorld, pos);
            }
        }
    }
}
