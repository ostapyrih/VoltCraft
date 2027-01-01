package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A flat thing on a wall, floor or ceiling that thin wires on the same wall lead to. */
public abstract class FixtureBlock extends Block implements EntityBlock {
    /** Away from the wall. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private final VoxelShape[] shapes = new VoxelShape[6];

    /** Size in pixels: across, up and out from the wall. At least 10 across and up, so that wires reach it. */
    protected FixtureBlock(Properties settings, double width, double height, double depth) {
        super(settings);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
        double x = (16.0 - width) / 2.0;
        double y = (16.0 - height) / 2.0;
        for (Direction facing : Direction.values()) {
            shapes[facing.get3DDataValue()] = switch (facing) {
                case NORTH -> Block.box(x, y, 16.0 - depth, 16.0 - x, 16.0 - y, 16.0);
                case SOUTH -> Block.box(x, y, 0.0, 16.0 - x, 16.0 - y, depth);
                case WEST -> Block.box(16.0 - depth, y, x, 16.0, 16.0 - y, 16.0 - x);
                case EAST -> Block.box(0.0, y, x, depth, 16.0 - y, 16.0 - x);
                case UP -> Block.box(x, 0.0, y, 16.0 - x, depth, 16.0 - y);
                case DOWN -> Block.box(x, 16.0 - depth, y, 16.0 - x, 16.0, 16.0 - y);
            };
        }
    }

    /** See {@link WireHost#contact}. */
    protected abstract int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core);

    /** See {@link WireHost#cableContact}. */
    protected int cableContact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return contact(state, side, sides, core);
    }

    /** What is printed beside a clamp. */
    public Component clampName(WireColor clamp) {
        return Component.translatable("voltcraft.clamp." + clamp.getSerializedName());
    }

    /** The clamp under a point of the front. */
    @Nullable
    public WireColor clampAt(BlockState state, BlockPos pos, Vec3 hit) {
        List<WireColor> clamps = clamps();
        double across = along(pos, hit, right(state.getValue(FACING)));
        return clamps.isEmpty() ? null : clamps.get(Math.clamp((int) Math.floor((across / 0.6 + 0.5) * clamps.size()), 0, clamps.size() - 1));
    }

    /** Whether water beside it stays out. */
    public boolean isSealed() {
        return false;
    }

    /** Clamps for single wires, from the viewer's left. */
    public List<WireColor> clamps() {
        return List.of(WireColor.BROWN, WireColor.BLUE);
    }

    protected List<WireHost.Joint> joints(BlockState state) {
        return List.of();
    }

    /** Pairs of nodes worth measuring at {@code hit}, the likeliest first. */
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        return new int[]{0, 1};
    }

    /** The viewer's right in front of the fixture. */
    public static Direction right(Direction facing) {
        return facing.getAxis().isVertical() ? Direction.WEST : facing.getCounterClockWise();
    }

    public static Direction up(Direction facing) {
        return facing == Direction.UP ? Direction.SOUTH : facing == Direction.DOWN ? Direction.NORTH : Direction.UP;
    }

    /** Distance of a point from the middle of the block, 0.5 at the edge. */
    static double along(BlockPos pos, Vec3 hit, Direction direction) {
        return hit.subtract(Vec3.atCenterOf(pos)).dot(Vec3.atLowerCornerOf(direction.getNormal()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FixtureBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing, SupportType.CENTER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos from) {
        return side == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)
            ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, neighbor, level, pos, from);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).get3DDataValue()];
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel world && level.getBlockEntity(pos) instanceof WireHost host) {
            GridManager.get(world).putWireHost(host);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (level instanceof ServerLevel world && !state.is(next.getBlock())) {
            OutletBank.dropCords(world, pos);
            GridManager.get(world).removeWireHost(pos);
            GridManager.get(world).removeAttachedBlock(pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
