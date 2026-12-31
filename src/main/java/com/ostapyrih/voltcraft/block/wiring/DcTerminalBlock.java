package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.simulation.wire.WireColor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Joins the plug of a 12 or 24 V adapter, or the lead of a power station, with wires for plus and minus. */
public class DcTerminalBlock extends FixtureBlock {
    static final Set<PlugType> CORDS = EnumSet.of(PlugType.DC_12, PlugType.DC_24, PlugType.SOLAR);
    public static final double DEPTH = 3.0;

    public DcTerminalBlock(Properties settings) {
        super(settings, 10.0, 10.0, DEPTH);
    }

    @Override
    protected List<WireColor> clamps() {
        return List.of(WireColor.RED, WireColor.BLACK);
    }

    /** The nodes are the pins of the plug. */
    @Override
    protected int contact(BlockState state, Direction side, Set<Direction> sides, WireColor core) {
        return core == WireColor.RED ? 0 : core == WireColor.BLACK ? 1 : -1;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("block.voltcraft.dc_terminal.hint").withStyle(ChatFormatting.GRAY));
    }
}
