package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.item.tool.WireStripperItem;
import com.ostapyrih.voltcraft.item.tool.InstrumentItem;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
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
    /** Insulation bridged by water. */
    private static final double LEAK_OHMS = 1000.0;
    private static final double RESIDUAL_TRIP_A = 0.03;
    private static final int LEAK_INTERVAL_TICKS = 20;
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
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                handle(event.getEntity(), event.getPos());
            }
        });
        bus.addListener(PlayerInteractEvent.LeftClickBlock.class, event -> {
            if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
                handle(event.getEntity(), event.getPos());
            }
        });
        bus.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel world && world.getGameTime() % LEAK_INTERVAL_TICKS == 0) {
                senseLeaks(world);
            }
        });
    }

    private static boolean isInsulatedTool(ItemStack stack) {
        return stack.getItem() instanceof InstrumentItem || stack.getItem() instanceof WireStripperItem;
    }

    /** The probes of instruments and the handles of pliers are insulated. */
    private static void handle(Player player, BlockPos pos) {
        if (player.level() instanceof ServerLevel world && !isInsulatedTool(player.getMainHandItem())
            && touchCase(world, pos, player)) {
            player.displayClientMessage(Component.translatable("voltcraft.shock.case").withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * A wet device leaks from its live parts to its metal case.
     *
     * @param volts between the case and the ground
     * @param leakAmps what flows off through the protective earth
     * @param node the live terminal it comes from
     */
    public record CaseFault(double volts, double leakAmps, BlockPos node) {
    }

    /** Null while the device at {@code pos} is dry or dead. */
    @Nullable
    public static CaseFault caseFault(ServerLevel world, BlockPos pos) {
        KernelAttachedBlock block = GridDevices.of(world.getBlockEntity(pos));
        if (block == null || !Earthing.touchesWater(world, pos)) {
            return null;
        }
        GridManager grid = GridManager.get(world);
        for (IslandContext island : grid.getIslands()) {
            Integer index = island.elementIndex().get(block.getBlockPos());
            if (index == null) {
                continue;
            }
            double live = 0.0;
            BlockPos from = null;
            for (int node : island.terminalIndices().get(index)) {
                double volts = voltsToEarth(grid, island.nodePosition(node));
                if (volts > live) {
                    live = volts;
                    from = island.nodePosition(node);
                }
            }
            if (from == null) {
                return null;
            }
            double ohms = Earthing.ohms(grid, world, pos);
            return ohms == Double.POSITIVE_INFINITY ? new CaseFault(live, 0.0, from)
                : new CaseFault(live * ohms / (ohms + LEAK_OHMS), live / (ohms + LEAK_OHMS), from);
        }
        return null;
    }

    /** A body touches the case of the device at {@code pos}. True when the current went through it. */
    public static boolean touchCase(ServerLevel world, BlockPos pos, LivingEntity living) {
        CaseFault fault = caseFault(world, pos);
        boolean wet = living.isInWater();
        return fault != null && fault.volts() >= (wet ? WET_LIMIT_V : DRY_LIMIT_V)
            && (wet || !glovesHold(world, living, fault.volts()))
            && shock(world, GridManager.get(world), fault.node(), living, fault.volts());
    }

    /** With an earthed case a residual-current breaker opens before anybody touches the device. */
    private static void senseLeaks(ServerLevel world) {
        GridManager grid = GridManager.get(world);
        for (IslandContext island : List.copyOf(grid.getIslands())) {
            if (island.blocks().stream().noneMatch(block -> block instanceof CircuitBreakerBlockEntity breaker
                && breaker.sensesLeakage() && !breaker.isTripped())) {
                continue;
            }
            for (KernelAttachedBlock block : island.blocks()) {
                CaseFault fault = world.isLoaded(block.getBlockPos()) ? caseFault(world, block.getBlockPos()) : null;
                if (fault != null && fault.leakAmps() >= RESIDUAL_TRIP_A) {
                    residualBreakersFeeding(grid, fault.node()).forEach(breaker -> breaker.trip(world));
                }
            }
        }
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

    /** Looks through the water around a swimmer for the bare conductor or live case that is felt most. */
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
            CaseFault fault = state.hasBlockEntity() ? caseFault(world, pos) : null;
            if (fault != null && fault.volts() / (1 + steps) >= felt) {
                felt = fault.volts() / (1 + steps);
                worst = fault.node();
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
