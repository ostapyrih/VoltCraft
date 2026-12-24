package com.ostapyrih.voltcraft.item.tool;

import com.ostapyrih.voltcraft.api.item.BatteryBaySpec;
import com.ostapyrih.voltcraft.api.item.CellSize;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.wiring.WiringBlockEntity;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.grid.CircuitProbe;
import com.ostapyrih.voltcraft.simulation.grid.Earthing;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.wire.WireRun;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Closes around one wire and stays on it while the player holds it nearby: live current and the highest seen,
 * which catches the surge of a motor that is starting. On an earth wire it finds leaks. Around a mains cable
 * the current there and back cancel out, as on a real one.
 */
public class ClampMeterItem extends InstrumentItem {
    /** Two AAA like a Fluke 323. The draw is an estimate: twice that of a multimeter, for the Hall sensor. */
    private static final BatteryBaySpec BAY = new BatteryBaySpec(CellSize.AAA, 2, 0.02, 2.0);
    private static final String OWN = "item.voltcraft.clamp_meter.";
    private static final double REACH = 6.0;
    private static final int DISPLAY_TICKS = 5;
    private static final int DRAIN_TICKS = 20;
    /** Not worth saving: the clamp comes off when the player leaves. */
    private static final Map<UUID, Clamped> CLAMPED = new HashMap<>();

    /** @param run null on a bare cable */
    private static final class Clamped {
        private final BlockPos pos;
        @Nullable
        private final WireRun run;
        private final BlockPos node;
        private double max;
        private int ticks;

        private Clamped(BlockPos pos, @Nullable WireRun run, BlockPos node) {
            this.pos = pos;
            this.run = run;
            this.node = node;
        }
    }

    public ClampMeterItem(Properties settings) {
        super(settings, BAY);
    }

    @Override
    protected InteractionResult measureAt(ItemStack stack, UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean wire = level.getBlockEntity(pos) instanceof WiringBlockEntity
            || level.getBlockEntity(pos) == null && level.getBlockState(pos).getBlock() instanceof AbstractGridBlock;
        if (!wire && GridDevices.of(level.getBlockEntity(pos)) == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel world) {
            Component problem = supplyProblem(player, stack, DRAIN_TICKS);
            if (problem == null && (!wire || !clamp(world, player, pos, context.getClickLocation()))) {
                problem = Component.translatable(OWN + "not_a_wire").withStyle(ChatFormatting.GOLD);
            }
            if (problem != null) {
                CLAMPED.remove(player.getUUID());
                player.displayClientMessage(problem, true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** False where there is no wire of a circuit. */
    public static boolean clamp(ServerLevel world, Player player, BlockPos pos, @Nullable Vec3 hit) {
        WireRun run = world.getBlockEntity(pos) instanceof WiringBlockEntity wiring ? wiring.runAt(hit) : null;
        CircuitProbe.Probe probe = CircuitProbe.probe(GridManager.get(world), world, pos, hit);
        if (probe == null && (run == null || !Earthing.isEarth(run))) {
            return false;
        }
        Clamped clamped = new Clamped(pos.immutable(), run, probe != null ? probe.node() : pos.immutable());
        CLAMPED.put(player.getUUID(), clamped);
        return amps(world, clamped) >= 0.0;
    }

    /** Current inside the jaws; -1 when the wire is gone. */
    private static double amps(ServerLevel world, Clamped clamped) {
        GridManager grid = GridManager.get(world);
        if (clamped.run != null) {
            if (!(world.getBlockEntity(clamped.pos) instanceof WiringBlockEntity wiring)
                || wiring.run(clamped.run.face(), clamped.run.lane()) == null) {
                return -1.0;
            }
            if (clamped.run.isMains()) {
                return 0.0;
            }
            if (Earthing.isEarth(clamped.run)) {
                return Earthing.leakAmps(world, clamped.pos, wiring.run(clamped.run.face(), clamped.run.lane()));
            }
        }
        PointReading reading = grid.readingAt(clamped.node);
        return reading != null ? reading.currentAmps() : -1.0;
    }

    /** Samples the wire; the current now and the highest since the clamp was put on, or null when it came off. */
    @Nullable
    public static double[] sample(ServerLevel world, Player player) {
        Clamped clamped = CLAMPED.get(player.getUUID());
        double amps = clamped == null || !world.isLoaded(clamped.pos)
            || player.distanceToSqr(Vec3.atCenterOf(clamped.pos)) > REACH * REACH ? -1.0 : amps(world, clamped);
        if (amps < 0.0) {
            CLAMPED.remove(player.getUUID());
            return null;
        }
        clamped.max = Math.max(clamped.max, amps);
        return new double[]{amps, clamped.max};
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(level instanceof ServerLevel world) || !(entity instanceof ServerPlayer player)) {
            return;
        }
        Clamped clamped = CLAMPED.get(player.getUUID());
        if (clamped == null) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof ClampMeterItem)) {
            CLAMPED.remove(player.getUUID());
            return;
        }
        if (!selected) {
            return;
        }
        double[] amps = sample(world, player);
        if (amps == null) {
            player.displayClientMessage(Component.translatable(OWN + "off").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (clamped.ticks % DRAIN_TICKS == 0 && !run(player, stack, DRAIN_TICKS)) {
            CLAMPED.remove(player.getUUID());
            player.displayClientMessage(supplyProblem(player, stack, DRAIN_TICKS), true);
            return;
        }
        if (clamped.ticks++ % DISPLAY_TICKS == 0) {
            boolean mains = clamped.run != null && clamped.run.isMains();
            PointReading reading = GridManager.get(world).readingAt(clamped.node);
            player.displayClientMessage(mains ? Component.translatable(OWN + "mains").withStyle(ChatFormatting.GOLD)
                : Component.translatable(OWN + "reading", MultimeterItem.number(amps[0]),
                    reading == null || reading.frequencyHz() > 0.0 ? "AC" : "DC", MultimeterItem.number(amps[1]))
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }
}
