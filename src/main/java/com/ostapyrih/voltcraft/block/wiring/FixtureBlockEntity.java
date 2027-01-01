package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Puts a fixture into the circuit; what it does is written in its block. */
public class FixtureBlockEntity extends BlockEntity implements WireHost {
    protected FixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public FixtureBlockEntity(BlockPos pos, BlockState state) {
        this(VoltcraftBlockEntityTypes.FIXTURE, pos, state);
    }

    protected final FixtureBlock block() {
        return (FixtureBlock) getBlockState().getBlock();
    }

    @Override
    public Direction fixtureFace() {
        return getBlockState().getValue(FixtureBlock.FACING).getOpposite();
    }

    @Override
    public int contact(Direction side, Set<Direction> sides, WireColor core) {
        return block().contact(getBlockState(), side, sides, core);
    }

    @Override
    public int cableContact(Direction side, Set<Direction> sides, WireColor core) {
        return block().cableContact(getBlockState(), side, sides, core);
    }

    @Override
    public Component clampName(WireColor clamp) {
        return block().clampName(clamp);
    }

    @Override
    public List<WireColor> clamps() {
        return block().clamps();
    }

    @Override
    public List<Joint> joints() {
        return block().joints(getBlockState());
    }

    @Override
    public boolean leadsThroughWall() {
        return block() instanceof WallGlandBlock;
    }

    @Override
    public BlockPos[] probeNodes(@Nullable Vec3 hit) {
        return Arrays.stream(block().probes(getBlockState(), worldPosition, hit))
            .mapToObj(node -> WireNodes.host(worldPosition, node)).toArray(BlockPos[]::new);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putWireHost(this);
        }
    }
}
