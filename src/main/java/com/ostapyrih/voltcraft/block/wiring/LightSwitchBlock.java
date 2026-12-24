package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Wall switch: breaks every wire that goes through it but the blue neutral. */
public class LightSwitchBlock extends FixtureBlock {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;
    private static final double CONTACT_OHMS = 0.005;

    public LightSwitchBlock(Properties settings) {
        super(settings, 10.0, 10.0, 2.0);
        registerDefaultState(defaultBlockState().setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(ON));
    }

    /** One wire is the supply, all others go behind the contact. */
    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        if (core == WireColor.BLUE) {
            return 1;
        }
        Direction supply = sides.stream().min(Comparator.naturalOrder()).orElse(side);
        return 2 + 2 * core.ordinal() + (side == supply ? 0 : 1);
    }

    @Override
    protected List<WireHost.Joint> joints(BlockState state) {
        List<WireHost.Joint> out = new ArrayList<>();
        for (WireColor core : WireColor.values()) {
            if (core != WireColor.BLUE && state.getValue(ON)) {
                out.add(new WireHost.Joint(2 + 2 * core.ordinal(), 3 + 2 * core.ordinal(), CONTACT_OHMS));
            }
        }
        return out;
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        return new int[]{2, 1, 3, 1, 2 + 2 * WireColor.RED.ordinal(), 2 + 2 * WireColor.BLACK.ordinal()};
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel world) {
            level.setBlock(pos, state.cycle(ON), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, state.getValue(ON) ? 1.1F : 1.4F);
            GridManager.get(world).markTopologyDirty();
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
