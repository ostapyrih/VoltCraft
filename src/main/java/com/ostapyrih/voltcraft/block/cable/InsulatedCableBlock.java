package com.ostapyrih.voltcraft.block.cable;

import com.ostapyrih.voltcraft.block.IElectricalConnectable;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Cable with insulation all round and exactly two bare ends; it conducts through the ends only,
 * so two such cables can lie side by side. The six direction properties mark the ends.
 *
 * <p>A cable is laid straight, or bent towards a cable end or device terminal waiting beside it.
 * Laying the next cable against the side of one whose other end is still free bends that one.
 * Sneaking lays it straight and bends nothing. Branches need a junction box or a busbar.</p>
 */
public class InsulatedCableBlock extends CableBlock {

    public InsulatedCableBlock(ConductorType conductorType, Properties settings) {
        super(conductorType, settings);
        this.registerDefaultState(withEnds(this.defaultBlockState(), Direction.NORTH, Direction.SOUTH));
    }

    public static BooleanProperty property(Direction side) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
    }

    /** {@code state} with its two bare ends at {@code a} and {@code b}. */
    public static BlockState withEnds(BlockState state, Direction a, Direction b) {
        for (Direction side : Direction.values()) {
            state = state.setValue(property(side), side == a || side == b);
        }
        return state;
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return state.getValue(property(side));
    }

    @Override
    public int getOpenFaces(BlockState state) {
        int faces = 0;
        for (Direction side : Direction.values()) {
            if (state.getValue(property(side))) {
                faces |= 1 << side.get3DDataValue();
            }
        }
        return faces;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level world = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        boolean straight = ctx.isSecondaryUseActive();
        BlockState state = this.defaultBlockState()
            .setValue(WATERLOGGED, world.getFluidState(pos).getType() == Fluids.WATER);

        Direction clicked = ctx.getClickedFace().getOpposite();
        BlockState against = world.getBlockState(pos.relative(clicked));
        if (straight && against.getBlock() instanceof InsulatedCableBlock && !joins(world, pos, clicked)) {
            for (Direction side : Direction.values()) {
                state = state.setValue(property(side), against.getValue(property(side)));
            }
            return state;
        }

        Direction start = chooseStart(ctx, clicked, straight);
        Direction end = start.getOpposite();
        if (!straight && !joins(world, pos, end)) {
            for (Direction side : Direction.values()) {
                if (side != start && awaitsCable(world, pos, side)) {
                    end = side;
                    break;
                }
            }
        }
        return withEnds(state, start, end);
    }

    private static Direction chooseStart(BlockPlaceContext ctx, Direction clicked, boolean straight) {
        Level world = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (joins(world, pos, clicked) || (!straight && freeEndOfSideways(world, pos, clicked) != null)) {
            return clicked;
        }
        Direction look = ctx.getNearestLookingDirection();
        boolean upAWall = clicked.getAxis().isHorizontal() && look.getAxis().isVertical();
        Direction back = upAWall ? look.getOpposite() : ctx.getHorizontalDirection().getOpposite();
        List<Direction> order = new ArrayList<>(List.of(back, back.getOpposite()));
        if (!straight) {
            for (Direction side : Direction.values()) {
                if (!order.contains(side)) {
                    order.add(side);
                }
            }
        }
        for (Direction side : order) {
            if (awaitsCable(world, pos, side)) {
                return side;
            }
        }
        return back;
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(world, pos, state, placer, stack);
        if (world.isClientSide() || placer == null || placer.isShiftKeyDown()) {
            return;
        }
        for (Direction side : Direction.values()) {
            Direction free = state.getValue(property(side)) ? freeEndOfSideways(world, pos, side) : null;
            if (free != null) {
                BlockPos bent = pos.relative(side);
                world.setBlock(bent, world.getBlockState(bent)
                    .setValue(property(free), false)
                    .setValue(property(side.getOpposite()), true), Block.UPDATE_ALL);
                return;
            }
        }
    }

    /** The ends stay as laid, whatever appears or disappears beside them. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            world.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world));
        }
        return state;
    }

    /** Whether the block at {@code side} would conduct into this position. */
    private static boolean joins(BlockGetter world, BlockPos pos, Direction side) {
        BlockPos neighbor = pos.relative(side);
        BlockState state = world.getBlockState(neighbor);
        return state.getBlock() instanceof IElectricalConnectable connectable
            ? connectable.canConnect(world, neighbor, side.getOpposite(), state)
            : GridDevices.hasTerminal(world, neighbor, side.getOpposite());
    }

    /** A device terminal or cable end pointing here, as opposed to a bare wire passing by. */
    private static boolean awaitsCable(BlockGetter world, BlockPos pos, Direction side) {
        Block block = world.getBlockState(pos.relative(side)).getBlock();
        return joins(world, pos, side) && (block instanceof InsulatedCableBlock
            || !(block instanceof IElectricalConnectable connectable) || !connectable.isThroughConductor());
    }

    /** Free end of the insulated cable at {@code side} when its insulation faces here, else null. */
    @Nullable
    private static Direction freeEndOfSideways(BlockGetter world, BlockPos pos, Direction side) {
        BlockPos neighbor = pos.relative(side);
        BlockState state = world.getBlockState(neighbor);
        if (!(state.getBlock() instanceof InsulatedCableBlock) || state.getValue(property(side.getOpposite()))) {
            return null;
        }
        return freeEnd(world, neighbor, state);
    }

    /** An end of this cable that joins nothing, or null. */
    @Nullable
    private static Direction freeEnd(BlockGetter world, BlockPos pos, BlockState state) {
        for (Direction side : Direction.values()) {
            if (state.getValue(property(side)) && !joins(world, pos, side)) {
                return side;
            }
        }
        return null;
    }
}
