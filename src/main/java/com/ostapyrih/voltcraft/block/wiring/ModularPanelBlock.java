package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.item.PanelModuleItem;
import com.ostapyrih.voltcraft.item.tool.WireStripperItem;
import com.ostapyrih.voltcraft.simulation.electrical.PanelModule;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Panel with two rails. The devices on the upper one follow each other from the supply to the bus and protect the
 * whole house; the lower one has an equal share of places for each of the three groups. Wires meet it exactly
 * as they meet a {@link PanelBlock}, which it can replace on the wall.
 */
public class ModularPanelBlock extends FixtureBlock {
    /** One place on the rail and the distance of the rails from the middle, in pixels. */
    public static final double PITCH = 2.0;
    public static final double RAIL = 3.2;
    public static final double DEPTH = 4.0;
    public static final int GROUPS = 3;
    private final int places;

    public ModularPanelBlock(Properties settings, int places) {
        super(settings, width(places), 14.0, DEPTH);
        this.places = places;
    }

    /** Pixels from side to side. */
    public static double width(int places) {
        return Math.clamp(places * PITCH / 2.0 + 4.0, 10.0, 15.0);
    }

    public int places() {
        return places;
    }

    public int columns() {
        return places / 2;
    }

    /** 0 for the devices of the whole house, then the groups from left to right. */
    public int chainOf(int place) {
        return place < columns() ? 0 : 1 + (place - columns()) / (columns() / GROUPS);
    }

    /** Pixels from the middle of the panel to the viewer's right. */
    public double across(int place) {
        return (place % columns() - (columns() - 1) / 2.0) * PITCH;
    }

    /** The same for the middle of a group, 0 to 2 from the left. */
    public double acrossGroup(int group) {
        return (group - (GROUPS - 1) / 2.0) * PITCH * columns() / GROUPS;
    }

    public double rise(int place) {
        return place < columns() ? RAIL : -RAIL;
    }

    public int placeAt(BlockState state, BlockPos pos, Vec3 hit) {
        double across = along(pos, hit, right(state.getValue(FACING))) * 16.0;
        int column = Math.clamp((int) Math.floor(across / PITCH + columns() / 2.0), 0, columns() - 1);
        return along(pos, hit, up(state.getValue(FACING))) > 0.0 ? column : columns() + column;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getClickedFace().getAxis().isVertical() ? null : super.getStateForPlacement(context);
    }

    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return PanelBlock.node(state, side, core);
    }

    @Override
    protected int[] probes(BlockState state, BlockPos pos, @Nullable Vec3 hit) {
        int chain = hit != null ? chainOf(placeAt(state, pos, hit)) : 0;
        return new int[]{chain == 0 ? PanelBlock.SUPPLY : PanelBlock.GROUPS + chain - 1, PanelBlock.NEUTRAL};
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ModularPanelBlockEntity(pos, state);
    }

    private static void say(Player player, String key, ChatFormatting color, Object... words) {
        player.displayClientMessage(Component.translatable("voltcraft.modular_panel." + key, words).withStyle(color), true);
    }

    /** A bigger panel in the hand takes the place of the one on the wall; wires and devices stay. */
    static boolean replace(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ModularPanelBlock next)
            || state.getBlock() instanceof ModularPanelBlock old && old.places() >= next.places()) {
            return false;
        }
        if (level instanceof ServerLevel world) {
            List<ModularPanelBlockEntity.Place> devices = world.getBlockEntity(pos) instanceof ModularPanelBlockEntity panel ? panel.takeAll() : List.of();
            world.setBlock(pos, next.defaultBlockState().setValue(FACING, state.getValue(FACING)), Block.UPDATE_ALL);
            if (world.getBlockEntity(pos) instanceof ModularPanelBlockEntity panel) {
                panel.takeOver(devices);
            }
            stack.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(state.getBlock()));
            VoltcraftSounds.play(level, pos, VoltcraftSounds.BREAKER_SWITCH);
            say(player, "replaced", ChatFormatting.GREEN);
        }
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (replace(stack, state, level, pos, player)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        int place = placeAt(state, pos, hit.getLocation());
        if (!(stack.getItem() instanceof PanelModuleItem) && !(stack.getItem() instanceof WireStripperItem)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ModularPanelBlockEntity panel) {
            if (stack.getItem() instanceof PanelModuleItem item) {
                if (panel.insert(place, item.module())) {
                    stack.consume(1, player);
                    VoltcraftSounds.play(level, pos, VoltcraftSounds.BREAKER_SWITCH);
                } else {
                    say(player, "taken", ChatFormatting.GOLD);
                }
            } else {
                takeOut(level, pos, player, panel, place);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void takeOut(Level level, BlockPos pos, Player player, ModularPanelBlockEntity panel, int place) {
        PanelModule module = panel.take(place);
        if (module != null) {
            player.getInventory().placeItemBackInInventory(new ItemStack(PanelModuleItem.of(module)));
            VoltcraftSounds.play(level, pos, VoltcraftSounds.BREAKER_SWITCH);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ModularPanelBlockEntity panel) {
            int place = placeAt(state, pos, hit.getLocation());
            PanelModule module = panel.module(place);
            if (player.isSecondaryUseActive()) {
                takeOut(level, pos, player, panel, place);
            } else if (module == PanelModule.VOLTAGE_RELAY) {
                Adjustable.open(player, pos, place, panel.settingsTitle(place));
            } else if (module != null) {
                panel.toggle(place);
                VoltcraftSounds.play(level, pos, VoltcraftSounds.BREAKER_SWITCH);
            } else {
                say(player, "empty", ChatFormatting.GRAY);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide() && !state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof ModularPanelBlockEntity panel) {
            panel.takeAll().forEach(place -> {
                if (place.module() != null) {
                    Block.popResource(level, pos, new ItemStack(PanelModuleItem.of(place.module())));
                }
            });
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("voltcraft.modular_panel.hint", columns(), columns() / GROUPS).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltcraft.modular_panel.hint.groups").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltcraft.modular_panel.hint.replace").withStyle(ChatFormatting.GRAY));
    }
}
