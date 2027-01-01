package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Switches that work one lamp from several places. A two-way switch joins its common screw to one of two travellers;
 * between two of them any number of crossover switches swap the travellers.
 */
public class ChangeoverSwitchBlock extends FixtureBlock {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;
    private static final double CONTACT_OHMS = 0.005;
    private static final List<WireColor> TWO_WAY = List.of(WireColor.BLACK, WireColor.BROWN, WireColor.GREY);
    private static final List<WireColor> CROSSOVER = List.of(WireColor.BROWN, WireColor.BLACK, WireColor.GREY, WireColor.BLUE);
    private final boolean crossover;

    public ChangeoverSwitchBlock(Properties settings, boolean crossover) {
        super(settings, 10.0, 10.0, 2.0);
        this.crossover = crossover;
        registerDefaultState(defaultBlockState().setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(ON));
    }

    /** The common screw is in the middle; a crossover has one pair on the left and one on the right. */
    @Override
    public List<WireColor> clamps() {
        return crossover ? CROSSOVER : TWO_WAY;
    }

    /** Nodes are numbered as the clamps from the left. */
    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return clamps().indexOf(core);
    }

    /** The cores of a cable have no place here: a live and a neutral would meet inside. */
    @Override
    protected int cableContact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return -1;
    }

    @Override
    public Component clampName(WireColor clamp) {
        int at = clamps().indexOf(clamp);
        return Component.translatable("voltcraft.clamp." + (crossover ? at < 2 ? "traveller_in" : "traveller_out"
            : at == 1 ? "common" : "traveller"), crossover ? at % 2 + 1 : at / 2 + 1);
    }

    @Override
    protected List<WireHost.Joint> joints(BlockState state) {
        boolean on = state.getValue(ON);
        return crossover ? List.of(new WireHost.Joint(0, on ? 3 : 2, CONTACT_OHMS), new WireHost.Joint(1, on ? 2 : 3, CONTACT_OHMS))
            : List.of(new WireHost.Joint(1, on ? 2 : 0, CONTACT_OHMS));
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        WireColor clamp = hit != null ? clampAt(state, pos, hit) : null;
        int first = clamp != null ? clamps().indexOf(clamp) : 0;
        return crossover ? new int[]{first, 0, 1, 2, 3, 0} : new int[]{first, 1, 1, 0, 1, 2};
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel world) {
            level.setBlock(pos, state.cycle(ON), Block.UPDATE_ALL);
            VoltcraftSounds.play(level, pos, VoltcraftSounds.WALL_SWITCH);
            GridManager.get(world).markTopologyDirty();
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltcraft.single_wires_only").withStyle(ChatFormatting.DARK_GRAY));
    }
}
