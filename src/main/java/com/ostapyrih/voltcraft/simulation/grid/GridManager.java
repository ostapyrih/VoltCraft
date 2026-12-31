package com.ostapyrih.voltcraft.simulation.grid;

import org.jetbrains.annotations.Nullable;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import com.ostapyrih.voltcraft.simulation.wire.WireHost;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.AbstractGridBlock;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative grid manager: kernel-owned island topology.
 *
 * <p>Discovery index ({@code knownCables} + {@code attachedBlocks}) is rebuilt into
 * {@link IslandContext} islands only when dirty. Each island owns its node-index map,
 * element/terminal/conductor lists, node count, kernel instance, omega, and fallback flag.</p>
 *
 * <p>Persistence is cables-only (no voltages, no states): {@link #toSaveData} /
 * {@link #fromSaveData} round-trip {@code knownCables}.</p>
 *
 * <p>Node rules: the node set is cable positions union declared terminal
 * positions of {@link KernelAttachedBlock}s. A cable and a terminal at the same
 * position are the same node. A block-entity position is NOT a node unless a
 * cable or terminal sits there. Conductors form only between two 6-Manhattan
 * adjacent cables (no diagonals), with the per-type base resistance averaged for
 * mixed gauges. A terminal is wired only by a cable placed at its own position:
 * bare terminals are empty space and never link to a neighbour, not even when two
 * devices face the same empty block.</p>
 *
 * <p>Passive switchgear (busbar, junction box, closed knife switch, closed contactor)
 * counts as a cable here: see {@link AbstractGridBlock#getNodeConductorType}.</p>
 *
 * <p>Devices touching each other: a terminal normally is the node at the neighbouring
 * position. When another attached block occupies that position, the position cannot be a
 * node, because that block's own terminals lie on both sides of it and would be shorted
 * through it. Two devices whose terminals point at each other share one private contact
 * node; a terminal facing a device that does not point back is an open stub
 * (see {@link #resolveTerminals}).</p>
 *
 * <p>Island connectivity = topology conductors OR same-block terminal
 * ownership: all terminals of one block land in the same island even with no
 * cable between them. Implemented with union-find (BFS-equivalent) over the
 * sorted node set; islands are ordered by their minimum node position, node
 * indices follow the sorted node order, and element indices follow the sorted
 * block-entity positions — all deterministic regardless of discovery order.
 * Zero-terminal elements are island-agnostic and are hosted by exactly one island
 * (the first in order) so they tick once per server tick.</p>
 *
 * <p>Index lifecycle: entries arrive via place/break hooks and chunk-load scans
 * (which imply a loaded chunk, so they mark it loaded); chunk unload clears the
 * loaded flag and drops attached-block references of that chunk (block entities are
 * re-registered by the next chunk-load scan), while cable entries are retained for
 * persistence. Rebuilds include only positions whose own chunk is currently loaded,
 * so unloaded chunks contribute nothing. No full scan runs per tick. Melts and
 * topology mutations are queued ({@code pendingBreaks}, dirty flag) and applied
 * at the next rebuild boundary only, never mid-tick.</p>
 */
public class GridManager extends SavedData {
    private static final int MELT_INTERVAL_TICKS = 20;
    private static final int AIR_INTERVAL_TICKS = 20;
    private static final double MELT_TEMP_C = 100.0;

    /** Deterministic position order used for every index map and island ordering.
     * Node {@code 0} in each island (the lowest-position node) is the kernel reference (V = 0). */
    public static final Comparator<BlockPos> POS_ORDER = Comparator
        .comparingInt((BlockPos pos) -> pos.getX())
        .thenComparingInt(BlockPos::getY)
        .thenComparingInt(BlockPos::getZ);

    /** Only +X/+Y/+Z are scanned so each unordered adjacent pair is visited once. */
    private static final Direction[] POSITIVE_DIRECTIONS = {Direction.EAST, Direction.UP, Direction.SOUTH};

    public static final String PERSISTENCE_KEY = "voltcraft_power_grids";

    /**
     * Pure-Java chunk key. {@code net.minecraft.util.math.ChunkPos} cannot be
     * used here: its static initializer requires bootstrapped registries, which
     * unit tests do not have. Production {@link ChunkPos} values are converted
     * at the boundary ({@link #onChunkLoad(ChunkPos)}).
     */
    public record ChunkKey(int x, int z) {
        static ChunkKey of(BlockPos pos) {
            return new ChunkKey(pos.getX() >> 4, pos.getZ() >> 4);
        }
    }

    // ---------------------------------------------------------------------
    // Persistence: cables only
    // ---------------------------------------------------------------------

    /** @param wear 0 for a new cable, 1 for one worn through */
    public record CableSaveData(BlockPos pos, String type, double wear) {
        public static final Codec<CableSaveData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(CableSaveData::pos),
            Codec.STRING.optionalFieldOf("type", ConductorType.INSULATED_COPPER.name()).forGetter(CableSaveData::type),
            Codec.DOUBLE.optionalFieldOf("wear", 0.0).forGetter(CableSaveData::wear)
        ).apply(instance, CableSaveData::new));
    }

    public record GridManagerSaveData(List<CableSaveData> cables) {
        public static final Codec<GridManagerSaveData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CableSaveData.CODEC.listOf().fieldOf("cables").forGetter(GridManagerSaveData::cables)
        ).apply(instance, GridManagerSaveData::new));
    }

    // ---------------------------------------------------------------------
    // Island topology index (kernel-owned; the only subsystem)
    // ---------------------------------------------------------------------

    private final Set<ChunkKey> loadedChunks = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<BlockPos, ConductorType> knownCables = new ConcurrentHashMap<>();
    /**
     * Open faces of cables that do not conduct on all six. Not persisted: a node takes part
     * only once its chunk is loaded, and loading reads the faces from the block states.
     */
    private final Map<BlockPos, Integer> cableFaces = new ConcurrentHashMap<>();
    /** Wear of cables that have any; ages with the cable and goes with it. */
    private final Map<BlockPos, Double> cableWear = new ConcurrentHashMap<>();
    private final Map<BlockPos, KernelAttachedBlock> attachedBlocks = new ConcurrentHashMap<>();
    /** Thin wires and the fixtures they lead to; their block entities hold them, so they are not saved here. */
    private final Map<BlockPos, WireHost> wireHosts = new ConcurrentHashMap<>();
    /** Phase angle of every running AC source, so that a rebuild does not shift it. */
    private final Map<BlockPos, Double> runningPhases = new HashMap<>();
    /** Game time of the running tick; -1 without a level, where all sources share angle 0. */
    private long gameTime = -1L;
    private final List<IslandContext> islands = new ArrayList<>();
    private final Set<BlockPos> pendingBreaks = new LinkedHashSet<>();
    private static final int EARTH_INTERVAL_TICKS = 10;
    private EarthFacts earth = EarthFacts.NONE;
    private volatile boolean topologyDirty = true;
    private boolean seeded = false;
    /** Air by position; 20 C everywhere until a world is known. Looked up when an island is built. */
    private Function<BlockPos, AmbientTemperature.Air> air = pos -> new AmbientTemperature.Air(GridConstants.AMBIENT_C, 0.0);
    /** Where the day stands between its coldest (-1) and warmest (1) hour. */
    private double dayWave;
    private CableScanner cableScanner = GridManager::defaultScan;

    /** World-scan hook, replaceable in tests (mockable seed source). */
    @FunctionalInterface
    public interface CableScanner {
        Map<BlockPos, ConductorType> scan(ServerLevel world, Set<ChunkKey> chunks);
    }

    public static final Codec<GridManager> CODEC = GridManagerSaveData.CODEC.xmap(
        GridManager::fromSaveData,
        GridManager::toSaveData
    );

    private static final SavedData.Factory<GridManager> FACTORY =
        new SavedData.Factory<>(GridManager::new, GridManager::load);

    public GridManager() {}

    // ---------------------------------------------------------------------
    // Persistence
    // ---------------------------------------------------------------------

    private static GridManager load(CompoundTag tag, HolderLookup.Provider registries) {
        return CODEC.parse(NbtOps.INSTANCE, tag)
            .resultOrPartial(error -> Voltcraft.LOGGER.error("Cable index is unreadable: {}", error))
            .orElseGet(GridManager::new);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return (CompoundTag) CODEC.encode(this, NbtOps.INSTANCE, tag).getOrThrow();
    }

    public GridManagerSaveData toSaveData() {
        List<CableSaveData> list = new ArrayList<>();
        List<Map.Entry<BlockPos, ConductorType>> entries = new ArrayList<>(knownCables.entrySet());
        entries.sort(Map.Entry.comparingByKey(POS_ORDER));
        for (Map.Entry<BlockPos, ConductorType> entry : entries) {
            list.add(new CableSaveData(entry.getKey().immutable(), entry.getValue().name(),
                getCableWear(entry.getKey())));
        }
        return new GridManagerSaveData(list);
    }

    public static GridManager fromSaveData(GridManagerSaveData data) {
        GridManager manager = new GridManager();
        if (data == null || data.cables() == null) {
            return manager;
        }
        for (CableSaveData cable : data.cables()) {
            if (cable == null || cable.pos() == null) {
                continue;
            }
            manager.putCableRaw(cable.pos().immutable(), parseConductorType(cable.type()));
            manager.setCableWear(cable.pos(), cable.wear());
        }
        manager.topologyDirty = true;
        return manager;
    }

    private static ConductorType parseConductorType(String name) {
        if (name == null) {
            return ConductorType.INSULATED_COPPER;
        }
        try {
            return ConductorType.valueOf(name);
        } catch (IllegalArgumentException e) {
            return ConductorType.INSULATED_COPPER;
        }
    }

    // ---------------------------------------------------------------------
    // Lifecycle wiring
    // ---------------------------------------------------------------------

    public static GridManager get(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(FACTORY, PERSISTENCE_KEY);
    }

    public static void register(IEventBus bus) {
        // Register server tick event: centralized kernel-island tick execution
        bus.addListener(LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof ServerLevel world) {
                get(world).tick(world);
            }
        });

        // Chunk boundaries: load scans the chunk for cables and attached block entities,
        // unload drops the chunk's attached-block references.
        bus.addListener(ChunkEvent.Load.class, event -> {
            if (event.getLevel() instanceof ServerLevel world && event.getChunk() instanceof LevelChunk chunk) {
                get(world).onChunkLoad(world, chunk);
            }
        });
        bus.addListener(ChunkEvent.Unload.class, event -> {
            if (event.getLevel() instanceof ServerLevel world) {
                get(world).onChunkUnload(event.getChunk().getPos());
            }
        });
    }

    /** Rods, water and wet devices change without telling the grid. */
    private void lookAtEarth(ServerLevel world) {
        EarthFacts now = EarthFacts.look(world, this, activeBlocks().values(),
            wireHosts.values().stream().filter(host -> isChunkLoaded(host.getBlockPos())).toList(), earth);
        if (!now.equals(earth)) {
            earth = now;
            markTopologyDirty();
        }
    }

    EarthFacts earthFacts() {
        return earth;
    }

    public void tick(ServerLevel world) {
        // Kernel island path. Tick order: rebuild if dirty -> per-island kernel.tick() ->
        // fallback branch stub -> melted scan (converged solutions only) -> queue break + dirty.
        // Mutations queued during island ticks apply at the next rebuild boundary only.
        if (!seeded && world != null) {
            // Seed only once there is something to seed from; an empty loaded set
            // would otherwise consume the one-shot seed for nothing.
            if (!loadedChunks.isEmpty()) {
                seedFromLoadedChunks(world);
                seeded = true;
            }
        } else if (!seeded) {
            seeded = true;
        }
        gameTime = world != null ? world.getGameTime() : -1L;
        if (world != null && (topologyDirty || world.getGameTime() % EARTH_INTERVAL_TICKS == 0)) {
            lookAtEarth(world);
        }
        if (topologyDirty) {
            applyPendingBreaks(world);
            if (world != null) {
                outletHosts().forEach(host -> host.outletBank().checkCords(world));
                air = pos -> AmbientTemperature.air(world, WireNodes.real(pos));
                dayWave = AmbientTemperature.dayWave(world.getDayTime());
            }
            rebuildIslands();
            topologyDirty = false;
        }
        boolean airMoves = world != null && world.getGameTime() % AIR_INTERVAL_TICKS == 0;
        if (airMoves) {
            dayWave = AmbientTemperature.dayWave(world.getDayTime());
        }
        for (IslandContext island : islands) {
            if (airMoves) {
                island.updateAir(dayWave);
            }
            tickIsland(island, world);
            if (world != null && world.getGameTime() % MELT_INTERVAL_TICKS == 0) {
                meltAroundHotCables(island, world);
            }
        }
    }

    /** Snow and ice within two blocks of a cable above 100 C thaw: what heating wire is for. */
    private static void meltAroundHotCables(IslandContext island, ServerLevel world) {
        for (Conductor conductor : island.conductors()) {
            if (!(conductor instanceof CableConductorAdapter cable) || cable.temperature() < MELT_TEMP_C
                || !world.isLoaded(WireNodes.real(cable.posA()))) {
                continue;
            }
            for (BlockPos pos : BlockPos.withinManhattan(WireNodes.real(cable.posA()), 2, 2, 2)) {
                if (!world.isLoaded(pos)) {
                    continue;
                }
                BlockState state = world.getBlockState(pos);
                if (state.is(Blocks.SNOW)) {
                    world.removeBlock(pos, false);
                } else if (state.is(Blocks.ICE)) {
                    world.setBlockAndUpdate(pos, world.dimensionType().ultraWarm()
                        ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
            }
        }
    }

    private void tickIsland(IslandContext island, ServerLevel world) {
        // Block pre-tick seam: each attached block runs its discrete phase (staging, trips, bookkeeping).
        for (KernelAttachedBlock block : island.blocks()) {
            block.tickElectrical(world);
        }
        // Block entities own the state between ticks: cranking, refuelling or swapping
        // cells edits it there, and the kernel must integrate from the edited values.
        pushBlockStatesToKernel(island);
        // Sources start, stop and change waveform without any topology change.
        island.refreshOmega();
        ElectricalKernel.KernelSolveResult observed = island.kernel().tick();
        island.setFallbackActive(observed.fallbackActive());
        island.setLastSolveResult(observed);
        if (observed.converged() && !observed.singular()) {
            syncKernelStatesToBlocks(island, world);
            // Melt detection only on a valid operating point: a diverged or singular
            // solve produces meaningless currents and must not destroy cables.
            for (Conductor conductor : island.kernel().findMeltedConductors()) {
                if (conductor instanceof CableConductorAdapter adapter
                    && adapter.breakCandidate() != null) {
                    pendingBreaks.add(adapter.breakCandidate());
                }
            }
        }
        // Else discard branch stub: kernel.tick() already gates integration on
        // converged && !singular, so failed operating points change no state.
        if (!pendingBreaks.isEmpty()) {
            markTopologyDirty();
        }
    }

    private static void pushBlockStatesToKernel(IslandContext island) {
        List<KernelAttachedBlock> blocks = island.blocks();
        for (int i = 0; i < blocks.size(); i++) {
            restoreElementState(island.kernel(), i, island.elements().get(i), blocks.get(i));
        }
    }

    private static void restoreElementState(ElectricalKernel kernel, int index,
                                            ElectricalElement element, KernelAttachedBlock block) {
        double[] state = block.getStateArray();
        if (state != null && state.length > 0 && state.length == element.stateCount()) {
            kernel.setElementState(index, state);
        }
    }

    private static void syncKernelStatesToBlocks(IslandContext island, ServerLevel world) {
        List<KernelAttachedBlock> blocks = island.blocks();
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock block = blocks.get(i);
            double[] before = world != null ? block.getStateArray() : null;
            block.setStateArray(island.kernel().getElementState(i));
            // Without this the chunk is never saved and charge/fuel revert on reload.
            if (world != null && !Arrays.equals(before, block.getStateArray())) {
                world.blockEntityChanged(block.getBlockPos());
            }
        }
    }

    // ---------------------------------------------------------------------
    // Island discovery index
    // ---------------------------------------------------------------------

    /**
     * Records a cable observation; implies its chunk is loaded. Marks dirty
     * (topology and persistence). World-free so tests can drive the index directly.
     */
    public void putCable(BlockPos pos, ConductorType type) {
        BlockPos imm = pos.immutable();
        knownCables.put(imm, type != null ? type : ConductorType.INSULATED_COPPER);
        loadedChunks.add(ChunkKey.of(imm));
        markTopologyDirty();
        setDirty();
    }

    /** Restricts a cable to the given faces ({@link AbstractGridBlock#getOpenFaces} bits). */
    public void setCableFaces(BlockPos pos, int faces) {
        Integer old = faces == AbstractGridBlock.ALL_FACES
            ? cableFaces.remove(pos) : cableFaces.put(pos.immutable(), faces);
        if (openFaces(pos) != (old != null ? old : AbstractGridBlock.ALL_FACES)) {
            markTopologyDirty();
        }
    }

    /** Wear of a cable, from 0 for a new one to 1 for one worn through. */
    public double getCableWear(BlockPos pos) {
        return cableWear.getOrDefault(pos, 0.0);
    }

    public void setCableWear(BlockPos pos, double wear) {
        double clamped = Math.max(0.0, Math.min(1.0, wear));
        if (clamped == getCableWear(pos)) {
            return;
        }
        if (clamped == 0.0) {
            cableWear.remove(pos);
        } else {
            cableWear.put(pos.immutable(), clamped);
        }
        setDirty();
    }

    private int openFaces(BlockPos pos) {
        return cableFaces.getOrDefault(pos, AbstractGridBlock.ALL_FACES);
    }

    private boolean isOpen(BlockPos cable, Direction side) {
        return (openFaces(cable) & 1 << side.get3DDataValue()) != 0;
    }

    private static int facesOf(BlockState state) {
        return state.getBlock() instanceof AbstractGridBlock block
            ? block.getOpenFaces(state) : AbstractGridBlock.ALL_FACES;
    }

    /** Records a cable without touching chunk state (used when restoring persisted data). */
    void putCableRaw(BlockPos pos, ConductorType type) {
        knownCables.put(pos.immutable(), type != null ? type : ConductorType.INSULATED_COPPER);
        markTopologyDirty();
    }

    public void removeCable(BlockPos pos) {
        knownCables.remove(pos);
        cableFaces.remove(pos);
        cableWear.remove(pos);
        markTopologyDirty();
        setDirty();
    }

    /** Records a kernel-attached block; implies its chunk and its terminals' chunks are loaded. Marks dirty. */
    public void putAttachedBlock(KernelAttachedBlock block) {
        if (block == null || block.getBlockPos() == null) {
            return;
        }
        BlockPos imm = block.getBlockPos().immutable();
        attachedBlocks.put(imm, block);
        loadedChunks.add(ChunkKey.of(imm));
        BlockPos[] terminals = block.getTerminalPositions();
        if (terminals != null) {
            for (BlockPos terminal : terminals) {
                if (terminal != null) {
                    loadedChunks.add(ChunkKey.of(terminal));
                }
            }
        }
        markTopologyDirty();
    }

    /** Records wiring or a fixture; call it again after every change to its wires. */
    public void putWireHost(WireHost host) {
        BlockPos pos = host.getBlockPos().immutable();
        wireHosts.put(pos, host);
        loadedChunks.add(ChunkKey.of(pos));
        markTopologyDirty();
    }

    @Nullable
    WireHost wireHost(BlockPos pos) {
        return wireHosts.get(pos);
    }

    public void removeWireHost(BlockPos pos) {
        if (wireHosts.remove(pos) != null) {
            markTopologyDirty();
        }
    }

    /** The socket or extension lead the device at {@code pos} is plugged into, or null. */
    @org.jetbrains.annotations.Nullable
    public OutletHost outletOf(BlockPos device) {
        for (OutletHost host : outletHosts()) {
            if (host.outletBank().cords().stream().anyMatch(cord -> cord.device().equals(device))) {
                return host;
            }
        }
        return null;
    }

    private List<OutletHost> outletHosts() {
        List<OutletHost> out = new ArrayList<>();
        wireHosts.values().forEach(host -> {
            if (host instanceof OutletHost outlet) {
                out.add(outlet);
            }
        });
        attachedBlocks.values().forEach(block -> {
            if (block.outlets() != null) {
                out.add(block.outlets());
            }
        });
        return out;
    }

    private void putBlockEntity(BlockEntity entity) {
        putAttachedBlock(GridDevices.of(entity));
        if (entity instanceof WireHost host) {
            putWireHost(host);
        }
    }

    /** Removes this very block; one that already took its place stays. */
    public void removeAttachedBlock(KernelAttachedBlock block) {
        if (attachedBlocks.remove(block.getBlockPos(), block)) {
            runningPhases.remove(block.getBlockPos());
            markTopologyDirty();
        }
    }

    public void removeAttachedBlock(BlockPos pos) {
        attachedBlocks.remove(pos);
        runningPhases.remove(pos);
        markTopologyDirty();
    }

    /**
     * Production chunk-load hook: marks the chunk loaded, then scans it for cables and
     * kernel-attached block entities so chunks that were not part of the initial seed
     * are discovered.
     */
    public void onChunkLoad(ServerLevel world, LevelChunk chunk) {
        if (chunk == null) {
            return;
        }
        ChunkPos cp = chunk.getPos();
        ChunkKey key = new ChunkKey(cp.x, cp.z);
        loadedChunks.add(key);
        Map<BlockPos, ConductorType> found = new HashMap<>();
        try {
            scanChunkInto(chunk, found);
            // The scan is authoritative: drop indexed nodes that are no longer there.
            if (knownCables.keySet().removeIf(pos -> ChunkKey.of(pos).equals(key) && !found.containsKey(pos))) {
                cableWear.keySet().retainAll(knownCables.keySet());
                markTopologyDirty();
                setDirty();
            }
        } catch (Exception ignored) {
            // A chunk that cannot be scanned contributes nothing this time.
        }
        for (Map.Entry<BlockPos, ConductorType> entry : found.entrySet()) {
            putCableRaw(entry.getKey(), entry.getValue());
            setCableFaces(entry.getKey(), facesOf(chunk.getBlockState(entry.getKey())));
        }
        try {
            Map<BlockPos, BlockEntity> entities = chunk.getBlockEntities();
            if (entities != null) {
                for (BlockEntity be : new ArrayList<>(entities.values())) {
                    putBlockEntity(be);
                }
            }
        } catch (Exception ignored) {
            // See above.
        }
        markDirtyIfChunkHasNodes(key);
    }

    /**
     * Chunks load and unload constantly while players move; only those holding a grid
     * node or terminal may trigger the (global) island rebuild.
     */
    private void markDirtyIfChunkHasNodes(ChunkKey key) {
        for (BlockPos pos : knownCables.keySet()) {
            if (ChunkKey.of(pos).equals(key)) {
                markTopologyDirty();
                return;
            }
        }
        for (Map.Entry<BlockPos, KernelAttachedBlock> entry : attachedBlocks.entrySet()) {
            if (ChunkKey.of(entry.getKey()).equals(key)) {
                markTopologyDirty();
                return;
            }
            BlockPos[] terminals = entry.getValue().getTerminalPositions();
            if (terminals == null) {
                continue;
            }
            for (BlockPos terminal : terminals) {
                if (terminal != null && ChunkKey.of(terminal).equals(key)) {
                    markTopologyDirty();
                    return;
                }
            }
        }
    }

    public void onChunkLoad(ChunkPos chunkPos) {
        onChunkLoad(chunkPos.x, chunkPos.z);
    }

    /**
     * Production chunk-unload hook: drops attached-block references that belong to the
     * chunk (stale block entities are re-registered on the next load scan), then clears
     * the loaded flag. Cable entries are retained for persistence.
     */
    public void onChunkUnload(ChunkPos chunkPos) {
        ChunkKey key = new ChunkKey(chunkPos.x, chunkPos.z);
        if (attachedBlocks.keySet().removeIf(pos -> ChunkKey.of(pos).equals(key))
            | wireHosts.keySet().removeIf(pos -> ChunkKey.of(pos).equals(key))) {
            markTopologyDirty();
        }
        onChunkUnload(chunkPos.x, chunkPos.z);
    }

    /** World-free overload so tests can drive chunk boundaries without Minecraft registries. */
    public void onChunkLoad(int chunkX, int chunkZ) {
        ChunkKey key = new ChunkKey(chunkX, chunkZ);
        loadedChunks.add(key);
        markDirtyIfChunkHasNodes(key);
    }

    /** World-free overload so tests can drive chunk boundaries without Minecraft registries. */
    public void onChunkUnload(int chunkX, int chunkZ) {
        ChunkKey key = new ChunkKey(chunkX, chunkZ);
        loadedChunks.remove(key);
        markDirtyIfChunkHasNodes(key);
    }

    /** Replaces the air temperature lookup, for tests without a world. */
    void setAmbient(ToDoubleFunction<BlockPos> ambient) {
        this.air = pos -> new AmbientTemperature.Air(ambient.applyAsDouble(pos), 0.0);
        markTopologyDirty();
    }

    public void setCableScanner(CableScanner scanner) {
        this.cableScanner = scanner != null ? scanner : GridManager::defaultScan;
    }

    /**
     * Seeds the cable index from a full scan of the currently loaded chunks,
     * then seeds kernel-attached block entities from the same chunks.
     * Runs at most once per manager lifetime (first tick with a non-empty loaded set).
     */
    public void seedFromLoadedChunks(ServerLevel world) {
        if (world == null || loadedChunks.isEmpty()) {
            return;
        }
        Map<BlockPos, ConductorType> found = cableScanner.scan(world, new HashSet<>(loadedChunks));
        if (found == null) {
            return;
        }
        for (Map.Entry<BlockPos, ConductorType> entry : found.entrySet()) {
            if (entry.getKey() != null) {
                putCableRaw(entry.getKey().immutable(), entry.getValue());
                setCableFaces(entry.getKey(), facesOf(world.getBlockState(entry.getKey())));
            }
        }
        seedAttachedBlocks(world);
        markTopologyDirty();
        setDirty();
    }

    /**
     * Production seed path for {@link KernelAttachedBlock} block entities. Walks only
     * chunks already in the loaded set (never touches unloaded chunks) and registers
     * every attached BE found via {@code LevelChunk.getBlockEntities()}. Null/world-safe:
     * a null world, an empty loaded set, or an unloadable chunk simply seeds nothing.
     * {@link #putAttachedBlock} re-marks each BE's chunk loaded, so the set only
     * grows by chunks that genuinely hold attached blocks.
     */
    public void seedAttachedBlocks(ServerLevel world) {
        if (world == null || loadedChunks.isEmpty()) {
            return;
        }
        for (ChunkKey chunk : new HashSet<>(loadedChunks)) {
            if (chunk == null) {
                continue;
            }
            LevelChunk worldChunk;
            try {
                worldChunk = world.getChunk(chunk.x(), chunk.z());
            } catch (Exception e) {
                continue;
            }
            if (worldChunk == null) {
                continue;
            }
            Map<BlockPos, BlockEntity> entities;
            try {
                entities = worldChunk.getBlockEntities();
            } catch (Exception e) {
                continue;
            }
            if (entities == null) {
                continue;
            }
            for (BlockEntity be : new ArrayList<>(entities.values())) {
                putBlockEntity(be);
            }
        }
        markTopologyDirty();
    }

    private static Map<BlockPos, ConductorType> defaultScan(ServerLevel world, Set<ChunkKey> chunks) {
        Map<BlockPos, ConductorType> found = new HashMap<>();
        for (ChunkKey chunk : chunks) {
            scanChunkInto(world.getChunk(chunk.x(), chunk.z()), found);
        }
        return found;
    }

    /** Section walk skips empty sections; far cheaper than a full height-column scan. */
    private static void scanChunkInto(LevelChunk worldChunk, Map<BlockPos, ConductorType> found) {
        ChunkPos cp = worldChunk.getPos();
        net.minecraft.world.level.chunk.LevelChunkSection[] sections = worldChunk.getSections();
        int bottomCoord = worldChunk.getMinSection();
        for (int s = 0; s < sections.length; s++) {
            net.minecraft.world.level.chunk.LevelChunkSection section = sections[s];
            // The palette check rejects sections without grid blocks before the 16^3 walk.
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof AbstractGridBlock)) {
                continue;
            }
            int baseY = (bottomCoord + s) * 16;
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        ConductorType type = nodeConductorType(section.getBlockState(x, y, z));
                        if (type != null) {
                            found.put(new BlockPos(cp.x * 16 + x, baseY + y, cp.z * 16 + z), type);
                        }
                    }
                }
            }
        }
    }

    /** Conductor type of the grid node this block state holds, or null when it holds none. */
    private static ConductorType nodeConductorType(BlockState state) {
        return state.getBlock() instanceof AbstractGridBlock block ? block.getNodeConductorType(state) : null;
    }

    public boolean isTopologyDirty() {
        return topologyDirty;
    }

    public void markTopologyDirty() {
        this.topologyDirty = true;
    }

    /** Test/reset helper: clears the index, islands, queues, and seed state. */
    public void clearTopology() {
        knownCables.clear();
        cableFaces.clear();
        cableWear.clear();
        attachedBlocks.clear();
        wireHosts.clear();
        earth = EarthFacts.NONE;
        islands.clear();
        pendingBreaks.clear();
        topologyDirty = true;
        seeded = true;
    }

    public Set<BlockPos> getKnownCablePositions() {
        return Collections.unmodifiableSet(new HashSet<>(knownCables.keySet()));
    }

    public Set<BlockPos> getPendingBreaks() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(pendingBreaks));
    }

    public List<IslandContext> getIslands() {
        return Collections.unmodifiableList(islands);
    }

    /** Island hosting the given block's element, or null when it is not part of any. */
    public IslandContext getIslandOf(KernelAttachedBlock block) {
        for (IslandContext island : islands) {
            Integer index = island.elementIndex().get(block.getBlockPos());
            if (index != null && island.blocks().get(index) == block) {
                return island;
            }
        }
        return null;
    }

    /** What an instrument finds at {@code pos}; null where there is no cable or bare terminal. */
    public PointReading readingAt(BlockPos pos) {
        IslandContext island = getIslandAt(pos);
        return island != null ? island.reading(pos) : null;
    }

    public IslandContext getIslandAt(BlockPos pos) {
        for (IslandContext island : islands) {
            if (island.nodeIndex().containsKey(pos)) {
                return island;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Island rebuild (BFS-equivalent connectivity via union-find)
    // ---------------------------------------------------------------------

    /**
     * Rebuilds every island from the current discovery index. Only positions in
     * loaded chunks participate; unloaded chunks contribute nothing.
     * Clears the dirty flag on completion (tick relies on this).
     *
     * <p>Warm-start carryover: solved node voltages are snapshot by position
     * before the rebuild and re-staged as each new kernel's initial iterate
     * (unknown nodes take the island mean, fully fresh islands keep the
     * loads-open bias), but only for islands that retain an active source:
     * seeding a sourceless island would sustain phantom nonzero equilibria
     * instead of the physical dead bus. Without this every cable break/restore
     * throws Newton back to the loads-open bias guess, which is a basin
     * lottery under load (collapsed fallback branch); carrying the voltages
     * keeps post-rebuild solves tracking the live branch.</p>
     */
    public void rebuildIslands() {
        Map<BlockPos, com.ostapyrih.voltcraft.simulation.core.Complex> warmSnapshot = snapshotVoltages();
        Map<Link, Double> temperatures = snapshotConductorTemperatures();
        Map<BlockPos, Integer> clashTicks = new HashMap<>();
        islands.forEach(island -> island.saveClashTicks(clashTicks));
        Map<BlockPos, ConductorType> cables = activeCables();
        Map<BlockPos, KernelAttachedBlock> blocks = activeBlocks();
        Map<BlockPos, WireHost> hosts = new TreeMap<>(POS_ORDER);
        wireHosts.forEach((pos, host) -> {
            if (isChunkLoaded(pos)) {
                hosts.put(pos, host);
            }
        });
        WireGraph wires = new WireGraph(hosts);
        Map<KernelAttachedBlock, BlockPos[]> terminalNodes = resolveTerminals(blocks, cables, wires);
        List<Branch> wireBranches = new ArrayList<>();
        wires.addBranches(wireBranches, cables, this::isOpen, blocks, terminalNodes);
        wires.addEarth(wireBranches, cables, this::isOpen, blocks, terminalNodes, earth);

        TreeSet<BlockPos> nodeSet = new TreeSet<>(POS_ORDER);
        nodeSet.addAll(cables.keySet());
        for (KernelAttachedBlock block : blocks.values()) {
            BlockPos[] terminals = terminalNodes.get(block);
            if (terminals == null) {
                continue;
            }
            for (BlockPos terminal : terminals) {
                if (terminal == null) {
                    continue;
                }
                nodeSet.add(terminal);
            }
        }

        for (Branch branch : wireBranches) {
            nodeSet.add(branch.a());
            nodeSet.add(branch.b());
        }

        List<BlockPos> nodes = new ArrayList<>(nodeSet);
        Map<BlockPos, Integer> nodeIndex = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            nodeIndex.put(nodes.get(i), i);
        }

        int[] parent = new int[nodes.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }

        List<Branch> branches = buildBranches(nodes, nodeIndex, cables, terminalNodes);
        branches.addAll(wireBranches);
        branches.sort(Comparator.comparing(Branch::a, POS_ORDER).thenComparing(Branch::b, POS_ORDER));
        for (Branch branch : branches) {
            union(parent, nodeIndex.get(branch.a()), nodeIndex.get(branch.b()));
        }
        // Same-block terminal ownership: every terminal of one block shares an island.
        // Only fully-loaded blocks union. A block with any terminal missing from the
        // node index (null, unloaded chunk, undiscovered) is deferred entirely until
        // its chunks load, keeping the union symmetric with the buildIsland candidacy
        // filter below.
        for (KernelAttachedBlock block : blocks.values()) {
            BlockPos[] terminals = terminalNodes.get(block);
            if (terminals == null || terminals.length < 2) {
                continue;
            }
            boolean fullyIndexed = true;
            for (BlockPos terminal : terminals) {
                if (terminal == null || !nodeIndex.containsKey(terminal)) {
                    fullyIndexed = false;
                    break;
                }
            }
            if (!fullyIndexed) {
                continue;
            }
            Integer first = null;
            for (BlockPos terminal : terminals) {
                Integer idx = nodeIndex.get(terminal);
                if (idx == null) {
                    continue;
                }
                if (first == null) {
                    first = idx;
                } else {
                    union(parent, first, idx);
                }
            }
        }

        Map<Integer, List<BlockPos>> groups = new TreeMap<>();
        for (BlockPos node : nodes) {
            int root = find(parent, nodeIndex.get(node));
            groups.computeIfAbsent(root, k -> new ArrayList<>()).add(node);
        }
        List<List<BlockPos>> orderedGroups = new ArrayList<>(groups.values());
        // Deterministic island order: sort by each group's minimum (already sorted) head.
        orderedGroups.sort((a, b) -> POS_ORDER.compare(a.get(0), b.get(0)));

        List<IslandContext> rebuilt = new ArrayList<>();
        for (int g = 0; g < orderedGroups.size(); g++) {
            // Zero-terminal elements are island-agnostic: host them in exactly one island
            // (the first) so each ticks once and its state is not overwritten by copies.
            rebuilt.add(buildIsland(orderedGroups.get(g), branches, blocks, terminalNodes, temperatures, g == 0));
        }
        for (IslandContext island : rebuilt) {
            stageWarmStart(island, warmSnapshot);
            island.restoreClashTicks(clashTicks);
        }
        islands.clear();
        islands.addAll(rebuilt);
        topologyDirty = false;
    }

    /**
     * Snapshots solved node voltages by world position from all current
     * islands (pre-rebuild operating point for {@link #rebuildIslands}).
     */
    private Map<BlockPos, com.ostapyrih.voltcraft.simulation.core.Complex> snapshotVoltages() {
        Map<BlockPos, com.ostapyrih.voltcraft.simulation.core.Complex> out = new HashMap<>();
        for (IslandContext island : islands) {
            com.ostapyrih.voltcraft.simulation.core.Complex[] sol = island.kernel().getLastSolution();
            if (sol == null) {
                continue;
            }
            for (Map.Entry<BlockPos, Integer> entry : island.nodeIndex().entrySet()) {
                int i = entry.getValue();
                if (i < 0 || i >= sol.length) {
                    continue;
                }
                com.ostapyrih.voltcraft.simulation.core.Complex v = sol[i];
                if (v != null && v.isFinite()) {
                    out.put(entry.getKey().immutable(), v);
                }
            }
        }
        return out;
    }

    /**
     * Stages a position-matched warm-start iterate on a freshly built island
     * kernel. Nodes with a snapshot reuse it; unknown nodes take the island
     * mean (a joined cable sits near bus potential, not zero); islands with
     * no snapshot at all keep the kernel default (loads-open bias).
     *
     * <p>Skipped entirely for islands with no active source: seeding a
     * sourceless island with live voltages sustains phantom nonzero
     * equilibria of the constant-power stamps (source removal / fuel
     * exhaustion must go dark, and only the bias point finds the physical
     * dead-bus solution).</p>
     */
    private static void stageWarmStart(IslandContext island,
        Map<BlockPos, com.ostapyrih.voltcraft.simulation.core.Complex> warmSnapshot) {
        if (warmSnapshot.isEmpty()) {
            return;
        }
        boolean hasSource = false;
        for (KernelAttachedBlock block : island.blocks()) {
            if (block.isActiveSource()) {
                hasSource = true;
                break;
            }
        }
        if (!hasSource) {
            return;
        }
        double reSum = 0.0;
        double imSum = 0.0;
        int count = 0;
        for (Map.Entry<BlockPos, Integer> entry : island.nodeIndex().entrySet()) {
            com.ostapyrih.voltcraft.simulation.core.Complex v = warmSnapshot.get(entry.getKey());
            if (v != null) {
                reSum += v.re;
                imSum += v.im;
                count++;
            }
        }
        if (count == 0) {
            return;
        }
        com.ostapyrih.voltcraft.simulation.core.Complex mean =
            new com.ostapyrih.voltcraft.simulation.core.Complex(reSum / count, imSum / count);
        com.ostapyrih.voltcraft.simulation.core.Complex[] init = new com.ostapyrih.voltcraft.simulation.core.Complex[island.nodeCount()];
        for (Map.Entry<BlockPos, Integer> entry : island.nodeIndex().entrySet()) {
            com.ostapyrih.voltcraft.simulation.core.Complex v = warmSnapshot.get(entry.getKey());
            init[entry.getValue()] = v != null ? v : mean;
        }
        island.kernel().setInitialVoltage(init);
    }

    private Map<BlockPos, ConductorType> activeCables() {
        Map<BlockPos, ConductorType> active = new HashMap<>();
        for (Map.Entry<BlockPos, ConductorType> entry : knownCables.entrySet()) {
            if (isChunkLoaded(entry.getKey())) {
                active.put(entry.getKey(), entry.getValue());
            }
        }
        return active;
    }

    private Map<BlockPos, KernelAttachedBlock> activeBlocks() {
        Map<BlockPos, KernelAttachedBlock> active = new HashMap<>();
        for (Map.Entry<BlockPos, KernelAttachedBlock> entry : attachedBlocks.entrySet()) {
            if (isChunkLoaded(entry.getKey())) {
                active.put(entry.getKey(), entry.getValue());
            }
        }
        for (OutletHost host : outletHosts()) {
            if (isChunkLoaded(host.getBlockPos())) {
                host.outletBank().adapters().forEach(adapter -> active.put(adapter.getBlockPos(), adapter));
                host.parts().forEach(part -> active.put(part.getBlockPos(), part));
            }
        }
        return active;
    }

    /** Unordered-by-construction cable link key: {@code a} precedes {@code b} on one axis. */
    private record Link(BlockPos a, BlockPos b) {
    }

    /** Cable temperatures survive a rebuild; otherwise every topology change would cool the grid. */
    private Map<Link, Double> snapshotConductorTemperatures() {
        Map<Link, Double> out = new HashMap<>();
        for (IslandContext island : islands) {
            for (Conductor conductor : island.conductors()) {
                if (conductor instanceof CableConductorAdapter cable) {
                    out.put(new Link(cable.posA(), cable.posB()), cable.temperature());
                }
            }
        }
        return out;
    }

    /**
     * Y offset of node keys that do not correspond to a world position (device-to-device
     * contacts and stubs). Far outside the build height, so they never collide with a
     * real node; the multiple keeps contacts on different axes and stubs apart.
     */
    private static final int VIRTUAL_NODE_Y = WireNodes.STEP;
    private static final int STUB_SLOT = 4;
    private static final int LEAD_SLOT = 20;

    private static boolean isVirtualNode(BlockPos node) {
        return WireNodes.isVirtual(node);
    }

    /**
     * Maps every declared terminal to its node key. Null entries mark terminals in
     * unloaded chunks; blocks without a terminal array are absent.
     */
    private Map<KernelAttachedBlock, BlockPos[]> resolveTerminals(
        Map<BlockPos, KernelAttachedBlock> blocks, Map<BlockPos, ConductorType> cables, WireGraph wires) {
        Map<BlockPos, BlockPos[]> declared = new HashMap<>();
        for (Map.Entry<BlockPos, KernelAttachedBlock> entry : blocks.entrySet()) {
            BlockPos[] terminals = entry.getValue().getTerminalPositions();
            if (terminals != null) {
                declared.put(entry.getKey(), terminals);
            }
        }
        Map<BlockPos, Integer> claims = new HashMap<>();
        for (BlockPos[] terminals : declared.values()) {
            for (BlockPos terminal : terminals) {
                if (terminal != null) {
                    claims.merge(terminal.immutable(), 1, Integer::sum);
                }
            }
        }
        Map<KernelAttachedBlock, BlockPos[]> resolved = new IdentityHashMap<>();
        for (Map.Entry<BlockPos, BlockPos[]> entry : declared.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockPos[] terminals = entry.getValue();
            TerminalRole[] roles = blocks.get(pos).getTerminalRoles();
            BlockPos[] nodes = new BlockPos[terminals.length];
            for (int i = 0; i < terminals.length; i++) {
                BlockPos terminal = terminals[i];
                if (terminal == null || !isChunkLoaded(terminal)) {
                    continue;
                }
                int same = Terminals.sameScrew(terminals, roles, i);
                if (same < i) {
                    nodes[i] = nodes[same]; // The neutral that three lines share is one screw.
                    continue;
                }
                if (isVirtualNode(terminal)) {
                    nodes[i] = terminal; // A plug or a node inside a fixture.
                    continue;
                }
                if (wires.hasHost(terminal)) {
                    Direction side = Direction.fromDelta(terminal.getX() - pos.getX(),
                        terminal.getY() - pos.getY(), terminal.getZ() - pos.getZ());
                    nodes[i] = side != null && wires.leadsTo(pos, side) ? leadNode(pos, i) : stubNode(pos, i);
                } else if (cables.containsKey(terminal)) {
                    // A whole block touches every screw of the face: two of them are shorted.
                    // Insulation facing the device leaves the terminal open.
                    Direction toDevice = Direction.fromDelta(pos.getX() - terminal.getX(),
                        pos.getY() - terminal.getY(), pos.getZ() - terminal.getZ());
                    nodes[i] = toDevice == null || isOpen(terminal, toDevice) ? leadNode(pos, i) : stubNode(pos, i);
                } else if (Terminals.isShared(terminals, roles, i)) {
                    nodes[i] = stubNode(pos, i); // Screws of two devices do not reach each other.
                } else if (blocks.containsKey(terminal) && pos.distManhattan(terminal) == 1) {
                    BlockPos[] facing = declared.get(terminal);
                    boolean pointsBack = facing != null && Arrays.asList(facing).contains(pos);
                    nodes[i] = pointsBack ? contactNode(pos, terminal) : stubNode(pos, i);
                } else {
                    // An empty space several devices face is a gap, not a joint.
                    nodes[i] = claims.get(terminal) > 1 ? stubNode(pos, i) : terminal.immutable();
                }
            }
            resolved.put(blocks.get(pos), nodes);
        }
        return resolved;
    }

    /** Shared node of two devices whose terminals point at each other; symmetric in its arguments. */
    private static BlockPos contactNode(BlockPos a, BlockPos b) {
        BlockPos low = POS_ORDER.compare(a, b) <= 0 ? a : b;
        int axis = a.getX() != b.getX() ? 1 : a.getY() != b.getY() ? 2 : 3;
        return low.above(VIRTUAL_NODE_Y * axis);
    }

    /** Private open node for terminal {@code index} of the block at {@code pos}. */
    private static BlockPos stubNode(BlockPos pos, int index) {
        return pos.above(VIRTUAL_NODE_Y * (STUB_SLOT + index));
    }

    /** Private node of terminal {@code index}, joined to the cable it faces by half a block of wire. */
    private static BlockPos leadNode(BlockPos pos, int index) {
        return pos.above(VIRTUAL_NODE_Y * (LEAD_SLOT + index));
    }

    /** @param cableBreak what burns when the branch melts */
    record Branch(BlockPos a, BlockPos b, double resistance, ConductorType hint,
                          BlockPos cableBreak, double length, CableConductorAdapter.Path path) {
        Branch(BlockPos a, BlockPos b, double resistance, ConductorType hint, BlockPos cableBreak, double length) {
            this(a, b, resistance, hint, cableBreak, length, CableConductorAdapter.Path.CIRCUIT);
        }

        /** No cable at all, so nothing that could burn. */
        boolean isFixed() {
            return cableBreak == null;
        }
    }

    private List<Branch> buildBranches(
        List<BlockPos> nodes,
        Map<BlockPos, Integer> nodeIndex,
        Map<BlockPos, ConductorType> cables,
        Map<KernelAttachedBlock, BlockPos[]> terminalNodes
    ) {
        List<Branch> branches = new ArrayList<>();
        for (BlockPos pos : nodes) {
            if (isVirtualNode(pos)) {
                continue; // Contacts and stubs belong to their devices only.
            }
            for (Direction dir : POSITIVE_DIRECTIONS) {
                BlockPos neighbor = pos.relative(dir);
                if (!nodeIndex.containsKey(neighbor)) {
                    continue;
                }
                ConductorType posType = cables.get(pos);
                ConductorType neighborType = cables.get(neighbor);
                // Both ends must be laid conductors: a bare terminal is an empty block
                // space, and current never crosses air to a cable or terminal beside it.
                if (posType != null && neighborType != null
                    && isOpen(pos, dir) && isOpen(neighbor, dir.getOpposite())) {
                    double resistance = (posType.getBaseResistance() + neighborType.getBaseResistance()) / 2.0;
                    // At a joint of two gauges the weaker one overheats first.
                    boolean posWeaker = posType.getMaxAmpacity() <= neighborType.getMaxAmpacity();
                    branches.add(new Branch(pos, neighbor, resistance, posWeaker ? posType : neighborType,
                        posWeaker ? pos : neighbor, 1.0));
                }
            }
        }
        // Node to node covers centre to centre. The half block between the last cable's centre
        // and the device closes the run, so N cables carry the resistance of N blocks and a
        // single cable between two devices still limits a short circuit and can burn.
        for (Map.Entry<KernelAttachedBlock, BlockPos[]> entry : terminalNodes.entrySet()) {
            BlockPos[] terminals = entry.getKey().getTerminalPositions();
            BlockPos[] resolved = entry.getValue();
            for (int i = 0; i < resolved.length; i++) {
                if (resolved[i] == null || !resolved[i].equals(leadNode(entry.getKey().getBlockPos(), i))) {
                    continue;
                }
                BlockPos cable = terminals[i].immutable();
                ConductorType type = cables.get(cable);
                if (type == null) {
                    continue; // Thin wires bring their own branches.
                }
                branches.add(new Branch(cable, resolved[i], type.getBaseResistance() / 2.0, type, cable, 0.5));
            }
        }
        return branches;
    }

    /** The soil under the first rod of the group; null without a rod. */
    @Nullable
    private BlockPos soilOf(List<BlockPos> group) {
        for (BlockPos node : group) {
            BlockPos pos = WireNodes.real(node);
            if (earth.rods().containsKey(pos) && node.equals(WireNodes.enclosure(pos))) {
                return WireNodes.soil(pos);
            }
        }
        return null;
    }

    private IslandContext buildIsland(
        List<BlockPos> connectedNodes,
        List<Branch> branches,
        Map<BlockPos, KernelAttachedBlock> blocks,
        Map<KernelAttachedBlock, BlockPos[]> terminalNodes,
        Map<Link, Double> temperatures,
        boolean hostsZeroTerminalElements
    ) {
        BlockPos soil = soilOf(connectedNodes);
        List<BlockPos> groupNodes = new ArrayList<>(connectedNodes);
        if (soil != null) {
            groupNodes.add(soil);
        }
        Set<BlockPos> groupSet = new HashSet<>(groupNodes);
        Map<BlockPos, Integer> localNodeIndex = new HashMap<>();
        for (int i = 0; i < groupNodes.size(); i++) {
            localNodeIndex.put(groupNodes.get(i), i);
        }

        // Blocks whose terminals touch this island, ordered by block position.
        // Partial-terminal NPE guard: a block participates in an island IFF its BE is
        // loaded AND every declared terminal is present in this island's group set.
        // The group set holds only loaded terminals, so the contains check covers both
        // chunk-loaded and indexed. Blocks with a terminal in an unloaded chunk are
        // excluded from ALL islands this rebuild (deferred until their chunks load)
        // instead of auto-unboxing a missing node index to an NPE. Null terminal sets
        // are skipped; 0-terminal elements form no nodes and are island-agnostic, so
        // only the hosting island (the first) takes them.
        List<KernelAttachedBlock> islandBlocks = new ArrayList<>();
        for (KernelAttachedBlock block : blocks.values()) {
            BlockPos[] terminals = terminalNodes.get(block);
            if (terminals == null) {
                continue;
            }
            if (terminals.length == 0) {
                if (hostsZeroTerminalElements) {
                    islandBlocks.add(block);
                }
                continue;
            }
            boolean allPresent = true;
            for (BlockPos terminal : terminals) {
                if (terminal == null || !groupSet.contains(terminal)) {
                    allPresent = false;
                    break;
                }
            }
            if (!allPresent) {
                continue;
            }
            islandBlocks.add(block);
        }
        islandBlocks.sort(Comparator.comparing(KernelAttachedBlock::getBlockPos, POS_ORDER));

        List<ElectricalElement> elements = new ArrayList<>();
        List<int[]> terminalIndices = new ArrayList<>();
        Map<BlockPos, Integer> elementIndex = new HashMap<>();
        for (int i = 0; i < islandBlocks.size(); i++) {
            KernelAttachedBlock block = islandBlocks.get(i);
            elementIndex.put(block.getBlockPos().immutable(), i);
            elements.add(block.getElement());
            BlockPos[] terminals = terminalNodes.get(block);
            int[] mapped = new int[terminals.length];
            for (int j = 0; j < mapped.length; j++) {
                mapped[j] = localNodeIndex.get(terminals[j]);
            }
            terminalIndices.add(mapped);
        }

        List<Conductor> conductors = new ArrayList<>();
        for (Branch branch : branches) {
            if (!groupSet.contains(branch.a()) || !groupSet.contains(branch.b())) {
                continue;
            }
            int nodeA = localNodeIndex.get(branch.a());
            int nodeB = localNodeIndex.get(branch.b());
            if (branch.isFixed()) {
                conductors.add(CableConductorAdapter.fixed(nodeA, nodeB, branch.resistance(), branch.a(), branch.b(),
                    air.apply(branch.a()).at(dayWave)).on(branch.path()));
                continue;
            }
            CableConductorAdapter cable = CableConductorAdapter.cableLink(nodeA, nodeB, branch.resistance(),
                branch.hint(), branch.a(), branch.b(), branch.cableBreak(), branch.length(),
                air.apply(branch.cableBreak()).at(dayWave));
            Double temperature = temperatures.get(new Link(branch.a(), branch.b()));
            if (temperature != null) {
                cable.setTemperature(temperature);
            }
            conductors.add(cable.on(branch.path()));
        }
        // Soil is one conductor without resistance, so networks that meet only there do not influence
        // each other: every island can have an earth of its own.
        if (soil != null) {
            earth.rods().forEach((rod, ohms) -> {
                BlockPos head = WireNodes.enclosure(rod);
                if (groupSet.contains(head)) {
                    conductors.add(CableConductorAdapter.fixed(localNodeIndex.get(head), localNodeIndex.get(soil), ohms,
                        head, soil, air.apply(head).at(dayWave)).on(CableConductorAdapter.Path.EARTH));
                }
            });
        }

        double omega = resolveOmega(islandBlocks);

        ElectricalKernel kernel = new ElectricalKernel();
        kernel.setNodeCount(groupNodes.size());
        kernel.setElements(elements, terminalIndices);
        kernel.setConductors(conductors);
        kernel.setOmega(omega);
        // Sync stub: restore kernel-owned state slots from block snapshots so a
        // rebuild does not silently zero stateful elements (state slots restore from BE snapshots above).
        for (int i = 0; i < islandBlocks.size(); i++) {
            restoreElementState(kernel, i, elements.get(i), islandBlocks.get(i));
        }

        IslandContext island = new IslandContext(kernel, elementIndex, localNodeIndex, islandBlocks,
            elements, terminalIndices, conductors, omega, groupNodes.size(), false);
        island.setSoil(soil != null ? localNodeIndex.get(soil) : -1);
        island.setAir(air, dayWave);
        island.setRunningPhases(gameTime >= 0L ? runningPhases : null, gameTime);
        island.refreshOmega();
        return island;
    }

    /**
     * Omega policy: no active source, or all-DC actives, gives {@code 0};
     * at least one active AC source gives its angular frequency.
     * Conductors and passives never determine omega.
     */
    static double resolveOmega(List<KernelAttachedBlock> islandBlocks) {
        for (KernelAttachedBlock block : islandBlocks) {
            if (block.isActiveSource() && block.isACSource()) {
                return 2.0 * Math.PI * block.outputFrequencyHz();
            }
        }
        return 0.0;
    }

    static int find(int[] parent, int x) {
        int root = x;
        while (parent[root] != root) {
            root = parent[root];
        }
        while (parent[x] != root) {
            int next = parent[x];
            parent[x] = root;
            x = next;
        }
        return root;
    }

    static void union(int[] parent, int a, int b) {
        int rootA = find(parent, a);
        int rootB = find(parent, b);
        if (rootA != rootB) {
            parent[Math.max(rootA, rootB)] = Math.min(rootA, rootB);
        }
    }

    private void applyPendingBreaks(ServerLevel world) {
        if (pendingBreaks.isEmpty()) {
            return;
        }
        for (BlockPos pos : new ArrayList<>(pendingBreaks)) {
            if (isVirtualNode(pos)) {
                BlockPos real = WireNodes.real(pos);
                WireHost host = wireHosts.get(real);
                KernelAttachedBlock device = attachedBlocks.get(real);
                OutletHost outlets = host instanceof OutletHost outlet ? outlet : device != null ? device.outlets() : null;
                if (world != null && outlets != null) {
                    outlets.outletBank().burn(world, WireNodes.slot(pos));
                } else if (world != null && host != null) {
                    host.burn(world, WireNodes.slot(pos));
                }
                continue;
            }
            knownCables.remove(pos);
            cableWear.remove(pos);
            // Never force-load a chunk just to break a block in it.
            if (world != null
                && world.hasChunkAt(pos)
                && nodeConductorType(world.getBlockState(pos)) != null) {
                world.destroyBlock(pos, false);
            }
        }
        pendingBreaks.clear();
        // Melted cables were removed from the persisted index.
        setDirty();
    }

    public Set<ChunkKey> getLoadedChunks() {
        return Collections.unmodifiableSet(loadedChunks);
    }

    public boolean isChunkLoaded(BlockPos pos) {
        return loadedChunks.contains(ChunkKey.of(pos));
    }

    // ---------------------------------------------------------------------
    // Placement / removal (island index updates)
    // ---------------------------------------------------------------------

    /**
     * Records a cable or passive switchgear placement in the island discovery index. Only
     * blocks that hold a node at their own position enter it (devices join islands through
     * their terminals once discovered); connectivity is derived from adjacency at rebuild,
     * so no manual neighbor linking is needed.
     */
    public void onConductorPlaced(ServerLevel world, BlockPos pos, ConductorType type) {
        if (world != null && nodeConductorType(world.getBlockState(pos)) != null) {
            putCable(pos, type); // marks topology + persistence dirty
            setCableFaces(pos, facesOf(world.getBlockState(pos)));
            for (Direction dir : Direction.values()) {
                BlockEntity be = world.getBlockEntity(pos.relative(dir));
                putAttachedBlock(GridDevices.of(be));
            }
        }
    }

    /**
     * Drops a cable index entry on removal. Mutations apply at the next rebuild boundary
     * through the normal dirty flag.
     */
    public void onConductorRemoved(ServerLevel world, BlockPos pos) {
        removeCable(pos); // marks topology + persistence dirty
    }
}