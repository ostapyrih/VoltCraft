package com.ostapyrih.voltcraft.block.cable;

import com.ostapyrih.voltcraft.api.electrical.Complex;
import com.ostapyrih.voltcraft.api.grid.IElectricalConnectable;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Passive topological electrical cable block.
 * Strict No-Wire-Ticking Law: Zero BlockEntity or per-block ticking.
 * Graph operations (admittance, Joule heating, failures) are executed centrally by
 * the kernel-owned island topology ({@code GridManager}).
 */
public class CableBlock extends AbstractGridBlock implements SimpleWaterloggedBlock {
    /** Bare skin burns on metal this hot. */
    private static final double BURN_TEMP_C = 70.0;

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape CORE_SHAPE = Block.box(5.5, 5.5, 5.5, 10.5, 10.5, 10.5);
    private static final VoxelShape UP_SHAPE = Block.box(5.5, 10.5, 5.5, 10.5, 16.0, 10.5);
    private static final VoxelShape DOWN_SHAPE = Block.box(5.5, 0.0, 5.5, 10.5, 5.5, 10.5);
    private static final VoxelShape NORTH_SHAPE = Block.box(5.5, 5.5, 0.0, 10.5, 10.5, 5.5);
    private static final VoxelShape SOUTH_SHAPE = Block.box(5.5, 5.5, 10.5, 10.5, 10.5, 16.0);
    private static final VoxelShape WEST_SHAPE = Block.box(0.0, 5.5, 5.5, 5.5, 10.5, 10.5);
    private static final VoxelShape EAST_SHAPE = Block.box(10.5, 5.5, 5.5, 16.0, 10.5, 10.5);

    private static final VoxelShape[] SHAPE_CACHE = new VoxelShape[64];

    static {
        for (int i = 0; i < 64; i++) {
            VoxelShape shape = CORE_SHAPE;
            if ((i & 1) != 0) shape = Shapes.or(shape, UP_SHAPE);
            if ((i & 2) != 0) shape = Shapes.or(shape, DOWN_SHAPE);
            if ((i & 4) != 0) shape = Shapes.or(shape, NORTH_SHAPE);
            if ((i & 8) != 0) shape = Shapes.or(shape, SOUTH_SHAPE);
            if ((i & 16) != 0) shape = Shapes.or(shape, WEST_SHAPE);
            if ((i & 32) != 0) shape = Shapes.or(shape, EAST_SHAPE);
            SHAPE_CACHE[i] = shape;
        }
    }

    private final ConductorType conductorType;

    public CableBlock(ConductorType conductorType, Properties settings) {
        super(settings);
        this.conductorType = conductorType;
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(NORTH, false)
            .setValue(SOUTH, false)
            .setValue(EAST, false)
            .setValue(WEST, false)
            .setValue(UP, false)
            .setValue(DOWN, false)
            .setValue(WATERLOGGED, false));
    }

    public ConductorType getConductorType() {
        return conductorType;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN, WATERLOGGED);
    }

    @Override
    public boolean isThroughConductor() {
        return true;
    }

    @Override
    protected boolean shouldSeedNode(BlockState state) {
        return true;
    }

    @Override
    protected ConductorType getPlacementConductorType() {
        return conductorType;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null; // Passive topological cable: no block entity, physics runs in the kernel islands.
    }

    private boolean connectsTo(BlockGetter world, BlockPos pos, Direction side) {
        BlockPos neighborPos = pos.relative(side);
        BlockState neighborState = world.getBlockState(neighborPos);
        if (neighborState.getBlock() instanceof IElectricalConnectable connectable) {
            return connectable.canConnect(world, neighborPos, side.getOpposite(), neighborState);
        }
        return false;
    }

    private int getShapeIndex(BlockState state) {
        int idx = 0;
        if (state.getValue(UP)) idx |= 1;
        if (state.getValue(DOWN)) idx |= 2;
        if (state.getValue(NORTH)) idx |= 4;
        if (state.getValue(SOUTH)) idx |= 8;
        if (state.getValue(WEST)) idx |= 16;
        if (state.getValue(EAST)) idx |= 32;
        return idx;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE_CACHE[getShapeIndex(state)];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level world = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        FluidState fluid = world.getFluidState(pos);

        return this.defaultBlockState()
            .setValue(UP, connectsTo(world, pos, Direction.UP))
            .setValue(DOWN, connectsTo(world, pos, Direction.DOWN))
            .setValue(NORTH, connectsTo(world, pos, Direction.NORTH))
            .setValue(SOUTH, connectsTo(world, pos, Direction.SOUTH))
            .setValue(WEST, connectsTo(world, pos, Direction.WEST))
            .setValue(EAST, connectsTo(world, pos, Direction.EAST))
            .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        Direction direction,
        BlockState neighborState,
        LevelAccessor world,
        BlockPos pos,
        BlockPos neighborPos
    ) {
        if (state.getValue(WATERLOGGED)) {
            world.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world));
        }

        return state
            .setValue(UP, connectsTo(world, pos, Direction.UP))
            .setValue(DOWN, connectsTo(world, pos, Direction.DOWN))
            .setValue(NORTH, connectsTo(world, pos, Direction.NORTH))
            .setValue(SOUTH, connectsTo(world, pos, Direction.SOUTH))
            .setValue(WEST, connectsTo(world, pos, Direction.WEST))
            .setValue(EAST, connectsTo(world, pos, Direction.EAST));
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected void entityInside(
        BlockState state,
        Level world,
        BlockPos pos,
        Entity entity
    ) {
        super.entityInside(state, world, pos, entity);
        if (world.isClientSide() || !(entity instanceof LivingEntity living)) {
            return;
        }

        ServerLevel serverWorld = (ServerLevel) world;
        // Node voltage comes from the kernel-owned island (last solved operating
        // point, magnitude form) instead of the deleted legacy grid.
        double voltage = 0.0;
        IslandContext island = GridManager.get(serverWorld).getIslandAt(pos);
        if (island != null) {
            double temperature = island.cableTemperature(pos);
            if (temperature >= BURN_TEMP_C) {
                living.hurt(serverWorld.damageSources().hotFloor(), (float) Math.min(6.0, temperature / BURN_TEMP_C));
            }
            if (conductorType.isInsulated()) {
                return;
            }
            Integer nodeIndex = island.nodeIndex().get(pos);
            Complex[] solved = island.kernel().getLastSolution();
            if (nodeIndex != null && solved != null
                && nodeIndex >= 0 && nodeIndex < solved.length && solved[nodeIndex] != null) {
                voltage = solved[nodeIndex].magnitude();
            }
        }
        if (voltage >= 50.0) {
            float damage = (float) Math.max(1.0, voltage / 25.0);
            living.hurt(serverWorld.damageSources().lightningBolt(), damage);

            if (conductorType == ConductorType.STEEL_FENCE) {
                double dx = living.getX() - (pos.getX() + 0.5);
                double dz = living.getZ() - (pos.getZ() + 0.5);
                living.knockback(1.2, -dx, -dz);
            }
        }
    }
}
