package com.ostapyrih.voltcraft.block.switchgear;

import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 100A manual disconnect knife switch.
 * Right-click flips the blade, opening or closing the electrical circuit.
 */
public class KnifeSwitchBlock extends AbstractGridBlock {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BooleanProperty.create("open");


    public KnifeSwitchBlock(Properties settings) {
        super(settings);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()); // The handle towards the player
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return (state.getValue(OPEN) ? DeviceOutlines.KNIFE_OPEN : DeviceOutlines.KNIFE_CLOSED).of(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return getShape(state, world, pos, context);
    }

    @Override
    public boolean canConnect(BlockGetter world, BlockPos pos, Direction side, BlockState state) {
        return !state.getValue(OPEN);
    }

    /**
     * Through-conductor when closed ( {@code canConnect} already returns false while
     * open, so an open blade never merges grids).
     */
    @Override
    public boolean isThroughConductor() {
        return true;
    }

    @Override
    protected ConductorType getPlacementConductorType() {
        return ConductorType.HEAVY_COPPER;
    }

    @Override
    protected boolean shouldSeedNode(BlockState state) {
        return !state.getValue(OPEN);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        boolean newOpen = !state.getValue(OPEN);
        world.setBlock(pos, state.setValue(OPEN, newOpen), Block.UPDATE_ALL);

        VoltcraftSounds.play(world, pos, newOpen ? VoltcraftSounds.KNIFE_SWITCH_OPEN : VoltcraftSounds.KNIFE_SWITCH_CLOSE);

        updateGridNode(world, pos, !newOpen);

        return InteractionResult.SUCCESS;
    }
}
