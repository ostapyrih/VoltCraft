package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Junction box on a wall: joins all wires of one colour, so it is where wires branch. The live core of a mains
 * cable is brown and the neutral one blue, so here a cable splits into single wires.
 */
public class WireBoxBlock extends FixtureBlock {
    private final boolean sealed;

    /** @param sealed with rubber where the wires go in */
    public WireBoxBlock(Properties settings, boolean sealed) {
        super(settings, 10.0, 10.0, 4.0);
        this.sealed = sealed;
    }

    @Override
    public boolean isSealed() {
        return sealed;
    }

    @Override
    public List<WireColor> clamps() {
        return List.of(WireColor.BROWN, WireColor.BLACK, WireColor.GREY, WireColor.BLUE);
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return core.ordinal();
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        return new int[]{WireColor.BROWN.ordinal(), WireColor.BLUE.ordinal(), WireColor.RED.ordinal(), WireColor.BLACK.ordinal()};
    }
}
