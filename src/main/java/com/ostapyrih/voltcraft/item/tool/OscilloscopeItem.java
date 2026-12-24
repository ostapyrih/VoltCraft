package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.CellSize;
import com.ostapyrih.voltcraft.screen.handler.OscilloscopeScreenHandler;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ScopeReading;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shows the curve of voltage and current. It runs, and drains its cell, while its screen is open. */
public class OscilloscopeItem extends InstrumentItem {
    /** Handheld scopes last about 8 hours on 3000 mAh. */
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.LI_ION_18650, 1, 1.4, 3.0);

    public OscilloscopeItem(Properties settings) {
        super(settings, BAY);
    }

    @Override
    protected InteractionResult measureAt(ItemStack stack, UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!MultimeterItem.isMeasurable(level, pos)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world) {
            Vec3 hit = context.getClickLocation();
            Direction side = context.getClickedFace();
            Component problem = supplyProblem(player, stack, OscilloscopeScreenHandler.DRAIN_TICKS);
            if (problem == null && ScopeReading.at(GridManager.get(world), world, pos, hit, side) == null) {
                problem = Component.translatable(KEY + "nothing");
            }
            if (problem != null) {
                player.displayClientMessage(problem, true);
            } else {
                player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new OscilloscopeScreenHandler(id, inventory,
                    () -> player.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0 ? null
                        : ScopeReading.at(GridManager.get(world), world, pos, hit, side), stack), getDescription()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
