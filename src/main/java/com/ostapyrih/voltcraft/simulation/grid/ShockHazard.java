package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.cable.CableBlock;
import com.ostapyrih.voltcraft.block.entity.switchgear.CircuitBreakerBlockEntity;
import com.ostapyrih.voltcraft.item.VoltcraftItems;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Electric shocks: a body between a bare conductor and the ground. The minus or neutral of every source counts
 * as earthed, so touching that side does nothing.
 */
public final class ShockHazard {
    public static final ResourceKey<DamageType> ELECTRIC_SHOCK = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "electric_shock"));
    /** Touch voltage limits of IEC 60364: 50 V on dry skin, 25 V on wet skin. */
    private static final double DRY_LIMIT_V = 50.0;
    private static final double WET_LIMIT_V = 25.0;
    private static final double GLOVES_LIMIT_V = 1000.0;
    private static final double VOLTS_PER_DAMAGE = 25.0;
    /** A residual-current breaker ends the shock within 30 ms: painful, not deadly. */
    private static final float SHORT_SHOCK_DAMAGE = 1.0F;
    private static final int WATER_REACH = 4;
    private static final int WATER_INTERVAL_TICKS = 20;
    /** One charge of the gloves per half second of contact, the time between two hits. */
    private static final int GLOVE_WEAR_TICKS = 10;

    private ShockHazard() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof LivingEntity living && living.level() instanceof ServerLevel world
                && (world.getGameTime() + living.getId()) % WATER_INTERVAL_TICKS == 0 && living.isInWater()) {
                swim(world, living);
            }
        });
    }

    /** A body touches the conductor at {@code cable}. True when the current went through it. */
    public static boolean touch(ServerLevel world, BlockPos cable, LivingEntity living) {
        GridManager grid = GridManager.get(world);
        double volts = voltsToEarth(grid, cable);
        boolean wet = living.isInWater();
        if (volts < (wet ? WET_LIMIT_V : DRY_LIMIT_V) || !wet && glovesHold(world, living, volts)) {
            return false;
        }
        return shock(world, grid, cable, living, volts);
    }

    /** Looks through the water around a swimmer for the bare conductor that is felt most. */
    private static void swim(ServerLevel world, LivingEntity living) {
        GridManager grid = GridManager.get(world);
        if (grid.getIslands().isEmpty()) {
            return;
        }
        Map<BlockPos, Integer> distance = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = living.blockPosition();
        distance.put(start, 0);
        queue.add(start);
        BlockPos worst = null;
        double felt = WET_LIMIT_V;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            int steps = distance.get(pos);
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof CableBlock cable && !cable.getConductorType().isInsulated()) {
                double volts = voltsToEarth(grid, pos) / (1 + steps);
                if (volts >= felt) {
                    felt = volts;
                    worst = pos;
                }
            }
            // Dry blocks beside the water are looked at, but lead no further.
            if (steps >= WATER_REACH || !state.getFluidState().is(FluidTags.WATER)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (world.isLoaded(next) && distance.putIfAbsent(next, steps + 1) == null) {
                    queue.add(next);
                }
            }
        }
        if (worst != null) {
            shock(world, grid, worst, living, felt);
        }
    }

    private static boolean shock(ServerLevel world, GridManager grid, BlockPos cable, LivingEntity living, double volts) {
        if (living.isSpectator()) {
            return false;
        }
        List<CircuitBreakerBlockEntity> tripping = residualBreakersFeeding(grid, cable);
        tripping.forEach(breaker -> breaker.trip(world));
        living.hurt(world.damageSources().source(ELECTRIC_SHOCK),
            tripping.isEmpty() ? (float) Math.max(1.0, volts / VOLTS_PER_DAMAGE) : SHORT_SHOCK_DAMAGE);
        return true;
    }

    private static boolean glovesHold(ServerLevel world, LivingEntity living, double volts) {
        if (volts > GLOVES_LIMIT_V) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = living.getItemInHand(hand);
            if (stack.is(VoltcraftItems.ELECTRICIAN_GLOVES)) {
                if (world.getGameTime() % GLOVE_WEAR_TICKS == 0) {
                    stack.hurtAndBreak(1, living, LivingEntity.getSlotForHand(hand));
                }
                return true;
            }
        }
        return false;
    }

    /** RMS voltage between {@code pos} and the earthed side of the sources in its circuit; 0 without a source. */
    static double voltsToEarth(GridManager grid, BlockPos pos) {
        IslandContext island = grid.getIslandAt(pos);
        PointReading here = island != null ? island.reading(pos) : null;
        if (here == null) {
            return 0.0;
        }
        PointReading earth = null;
        for (int i = 0; i < island.blocks().size(); i++) {
            KernelAttachedBlock block = island.blocks().get(i);
            if (block.isSeriesDevice() || !block.isActiveSource()) {
                continue;
            }
            TerminalRole[] roles = block.getTerminalRoles();
            int[] nodes = island.terminalIndices().get(i);
            for (int k = 0; k < Math.min(roles.length, nodes.length); k++) {
                PointReading at = roles[k].isReturn() ? island.reading(island.nodePosition(nodes[k])) : null;
                // In a string of batteries only the lowest minus is earthed.
                if (at != null && at.circuit().equals(here.circuit())
                    && (earth == null || at.frequencyHz() == 0.0 && at.voltage().re < earth.voltage().re)) {
                    earth = at;
                }
            }
        }
        double volts = here.voltsTo(earth);
        // A piece cut off by an open breaker floats: whatever the solver finds there drives no current.
        return volts >= WET_LIMIT_V && reachesSource(island, island.nodeIndex().get(pos), null) ? volts : 0.0;
    }

    /** Residual-current breakers that every way from a source to {@code pos} goes through. */
    private static List<CircuitBreakerBlockEntity> residualBreakersFeeding(GridManager grid, BlockPos pos) {
        List<CircuitBreakerBlockEntity> found = new ArrayList<>();
        IslandContext island = grid.getIslandAt(pos);
        for (KernelAttachedBlock block : island.blocks()) {
            if (block instanceof CircuitBreakerBlockEntity breaker && breaker.sensesLeakage() && !breaker.isTripped()
                && !reachesSource(island, island.nodeIndex().get(pos), breaker)) {
                found.add(breaker);
            }
        }
        return found;
    }

    private static boolean reachesSource(IslandContext island, int start, KernelAttachedBlock without) {
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < island.nodeCount(); i++) {
            links.add(new ArrayList<>());
        }
        island.conductors().forEach(cable -> CircuitProbe.link(links, cable.nodeA(), cable.nodeB()));
        boolean[] fed = new boolean[island.nodeCount()];
        for (int i = 0; i < island.blocks().size(); i++) {
            KernelAttachedBlock block = island.blocks().get(i);
            int[] nodes = island.terminalIndices().get(i);
            if (block.isSeriesDevice()) {
                for (int k = 0; k + 1 < nodes.length; k += 2) {
                    if (block != without && !block.isPairOpen(k)) {
                        CircuitProbe.link(links, nodes[k], nodes[k + 1]);
                    }
                }
            } else if (block.isActiveSource()) {
                for (int k = Math.max(0, block.outputTerminal()); k < nodes.length; k++) {
                    fed[nodes[k]] = true;
                }
            }
        }
        boolean[] reached = new boolean[island.nodeCount()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        reached[start] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            int node = queue.poll();
            if (fed[node]) {
                return true;
            }
            for (int next : links.get(node)) {
                if (!reached[next]) {
                    reached[next] = true;
                    queue.add(next);
                }
            }
        }
        return false;
    }
}
