package com.ostapyrih.voltcraft.simulation.grid;

import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import com.ostapyrih.voltcraft.simulation.core.PointReading;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * Structural snapshot of one electrically isolated island.
 *
 * <p>Shape (island contract): {@link #kernel}, {@link #elementIndex}
 * ({@code BlockPos -> int}, keyed by block-entity position, sorted by
 * {@code BlockPos} so indices are deterministic regardless of discovery order),
 * {@link #nodeIndex} ({@code BlockPos -> int}, sorted node positions),
 * {@link #blocks}, {@link #elements}, {@link #terminalIndices} (per-element
 * kernel node indices), {@link #conductors}, {@link #omega}, plus
 * {@link #nodeCount} and the mutable {@link #fallbackActive} flag observed
 * after each tick.</p>
 */
public final class IslandContext {
    /** Under- and over-frequency relays of small sources are set around half a hertz. */
    private static final double MAX_FREQUENCY_DIFFERENCE_HZ = 0.5;
    /** A quarter of a second, long enough for a changed frequency to pass through a chain of transformers. */
    private static final int CLASH_TRIP_TICKS = 5;

    private final ElectricalKernel kernel;
    private final Map<BlockPos, Integer> elementIndex;
    private final Map<BlockPos, Integer> nodeIndex;
    private final List<KernelAttachedBlock> blocks;
    private final List<ElectricalElement> elements;
    private final List<int[]> terminalIndices;
    private final List<Conductor> conductors;
    private double omega;
    /** Galvanic component per node: converters couple an island without joining their two sides. */
    private final int[] galvanicComponents;
    private final double[] elementOmega;
    private final Waveform[] elementWaveform;
    private final double[] elementAmbient;
    private AmbientTemperature.Air[] elementAir = {};
    private AmbientTemperature.Air[] conductorAir = {};
    private final BlockPos[] nodePositions;
    /** AC networks by galvanic component; a component that is absent is DC. */
    private final Map<Integer, AcFeed> acFeeds = new java.util.HashMap<>();
    private final Map<BlockPos, List<KernelAttachedBlock>> inputCircuits = new java.util.HashMap<>();
    private final Map<BlockPos, List<KernelAttachedBlock>> outputCircuits = new java.util.HashMap<>();
    private final int nodeCount;
    private boolean fallbackActive;
    /** Ticks for which two AC sources of different frequency have shared a circuit. */
    private int clashTicks;
    private ElectricalKernel.KernelSolveResult lastSolveResult;

    private record AcFeed(double frequencyHz, Waveform waveform) {
        AcFeed joinedBy(AcFeed other) {
            return other.waveform.distortion() > waveform.distortion() ? new AcFeed(frequencyHz, other.waveform) : this;
        }
    }

    public IslandContext(
        ElectricalKernel kernel,
        Map<BlockPos, Integer> elementIndex,
        Map<BlockPos, Integer> nodeIndex,
        List<KernelAttachedBlock> blocks,
        List<ElectricalElement> elements,
        List<int[]> terminalIndices,
        List<Conductor> conductors,
        double omega,
        int nodeCount,
        boolean fallbackActive
    ) {
        this.kernel = kernel;
        this.elementIndex = Collections.unmodifiableMap(elementIndex);
        this.nodeIndex = Collections.unmodifiableMap(nodeIndex);
        this.blocks = Collections.unmodifiableList(blocks);
        this.elements = Collections.unmodifiableList(elements);
        List<int[]> terminalCopy = new java.util.ArrayList<>(terminalIndices.size());
        for (int[] t : terminalIndices) {
            terminalCopy.add(t.clone());
        }
        this.terminalIndices = Collections.unmodifiableList(terminalCopy);
        this.conductors = Collections.unmodifiableList(conductors);
        this.omega = omega;
        this.nodeCount = nodeCount;
        this.galvanicComponents = galvanicComponents(nodeCount, terminalIndices, conductors);
        this.elementOmega = new double[elements.size()];
        this.elementWaveform = new Waveform[elements.size()];
        java.util.Arrays.fill(elementWaveform, Waveform.DC);
        this.nodePositions = new BlockPos[nodeCount];
        nodeIndex.forEach((pos, index) -> nodePositions[index] = pos);
        this.elementAmbient = new double[elements.size()];
        java.util.Arrays.fill(elementAmbient, GridConstants.AMBIENT_C);
        this.fallbackActive = fallbackActive;
    }

    /** Adds this island's running frequency-relay count to {@code byBlock}, so a rebuild can hand it on. */
    void saveClashTicks(Map<BlockPos, Integer> byBlock) {
        if (clashTicks > 0) {
            elementIndex.keySet().forEach(pos -> byBlock.put(pos, clashTicks));
        }
    }

    /** Takes the count over from before a rebuild; the next tick clears it if the clash is gone. */
    void restoreClashTicks(Map<BlockPos, Integer> byBlock) {
        for (BlockPos pos : elementIndex.keySet()) {
            clashTicks = Math.max(clashTicks, byBlock.getOrDefault(pos, 0));
        }
    }

    public ElectricalKernel kernel() {
        return kernel;
    }

    public Map<BlockPos, Integer> elementIndex() {
        return elementIndex;
    }

    public Map<BlockPos, Integer> nodeIndex() {
        return nodeIndex;
    }

    public List<KernelAttachedBlock> blocks() {
        return blocks;
    }

    public List<ElectricalElement> elements() {
        return elements;
    }

    public List<int[]> terminalIndices() {
        return terminalIndices;
    }

    public List<Conductor> conductors() {
        return conductors;
    }

    public double omega() {
        return omega;
    }

    /**
     * Re-derives AC/DC from the sources active right now. An element sees the waveform of
     * the galvanic network it draws from, so a battery feeding an inverter stays DC even
     * though the inverter's output, in the same island, is AC. Where several AC sources
     * share a network, the first by position sets its frequency and the most distorted one
     * its shape.
     */
    void refreshOmega() {
        this.omega = GridManager.resolveOmega(blocks);
        this.kernel.setOmega(omega);
        acFeeds.clear();
        boolean mixed = false;
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock block = blocks.get(i);
            int[] terminals = terminalIndices.get(i);
            if (terminals.length > 0 && block.isActiveSource() && block.isACSource()) {
                elements.get(i).setOutputPhase(block.outputPhaseRadians());
                AcFeed feed = new AcFeed(block.outputFrequencyHz(), block.outputWaveform());
                AcFeed joined = acFeeds.merge(galvanicComponents[terminals[sourcePort(i)]], feed, AcFeed::joinedBy);
                mixed |= clashes(joined.frequencyHz(), feed.frequencyHz());
            }
        }
        clashTicks = mixed ? clashTicks + 1 : 0;
        if (clashTicks >= CLASH_TRIP_TICKS) {
            clashTicks = 0;
            tripClashingSources();
        }
        for (int i = 0; i < elementOmega.length; i++) {
            int[] terminals = terminalIndices.get(i);
            AcFeed ac = terminals.length > 0 ? acFeeds.get(galvanicComponents[terminals[0]]) : null;
            elementOmega[i] = ac != null ? 2.0 * Math.PI * ac.frequencyHz() : 0.0;
            elementWaveform[i] = ac != null ? ac.waveform() : Waveform.DC;
        }
        this.kernel.setElementOmega(elementOmega);
    }

    /** First terminal of the pair a block sources on; four-terminal converters use their output pair [2..3]. */
    private int sourcePort(int block) {
        return terminalIndices.get(block).length >= 4 ? 2 : 0;
    }

    private static boolean clashes(double hzA, double hzB) {
        return Math.abs(hzA - hzB) > MAX_FREQUENCY_DIFFERENCE_HZ;
    }

    /**
     * Between sources of different frequency the phase angle never stops turning, so they
     * short each other many times a second. The frequency relay of every one of them opens.
     * Sources that share only one wire form no loop and are left alone.
     */
    private void tripClashingSources() {
        List<KernelAttachedBlock> clashing = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock source = blocks.get(i);
            if (terminalIndices.get(i).length == 0 || !source.isActiveSource() || !source.isACSource()) {
                continue;
            }
            for (int other : circuitOf(i, sourcePort(i), this::sourcePort)) {
                KernelAttachedBlock peer = blocks.get(other);
                if (peer.isActiveSource() && peer.isACSource()
                    && clashes(source.outputFrequencyHz(), peer.outputFrequencyHz())) {
                    clashing.add(source);
                    break;
                }
            }
        }
        clashing.forEach(KernelAttachedBlock::onFrequencyClash);
    }

    /** Input frequency in Hz seen by the block at {@code pos}; 0 for DC or an unknown block. */
    public double inputFrequencyHz(BlockPos pos) {
        Integer index = elementIndex.get(pos);
        return index == null ? 0.0 : elementOmega[index] / (2.0 * Math.PI);
    }

    /** Shape of the voltage feeding the block at {@code pos}; {@link Waveform#DC} for an unknown block. */
    public Waveform inputWaveform(BlockPos pos) {
        Integer index = elementIndex.get(pos);
        return index == null ? Waveform.DC : elementWaveform[index];
    }

    /**
     * Blocks sharing a closed circuit with the input pair (terminals 0 and 1) of the block
     * at {@code pos}, itself included. A device hanging on one wire, or looped only with
     * other such devices, can exchange no power with it and is left out. The topology of an
     * island never changes, so the result is computed once.
     */
    public List<KernelAttachedBlock> blocksInInputCircuit(BlockPos pos) {
        return inputCircuits.computeIfAbsent(pos.immutable(), p -> findCircuit(p, 0));
    }

    /** Same for the output pair (terminals 2 and 3) of a converter. */
    public List<KernelAttachedBlock> blocksInOutputCircuit(BlockPos pos) {
        return outputCircuits.computeIfAbsent(pos.immutable(), p -> findCircuit(p, 2));
    }

    /**
     * Two elements lie on a common loop iff no single net separates them. Nets are the
     * cable-connected node groups; every element port is an edge between two nets.
     */
    private List<KernelAttachedBlock> findCircuit(BlockPos pos, int port) {
        Integer self = elementIndex.get(pos);
        if (self == null || terminalIndices.get(self).length < port + 2) {
            return List.of();
        }
        return circuitOf(self, port, i -> 0).stream().map(blocks::get).toList();
    }

    /** Indices of the blocks whose terminal pair {@code portOf} is on a loop with the given pair of {@code self}. */
    private List<Integer> circuitOf(int self, int port, IntUnaryOperator portOf) {
        int[] net = galvanicComponents(nodeCount, List.of(), conductors);
        Map<Integer, List<Integer>> links = new java.util.HashMap<>();
        for (int[] t : terminalIndices) {
            for (int pair = 0; pair + 1 < t.length; pair += 2) {
                links.computeIfAbsent(net[t[pair]], k -> new java.util.ArrayList<>()).add(net[t[pair + 1]]);
                links.computeIfAbsent(net[t[pair + 1]], k -> new java.util.ArrayList<>()).add(net[t[pair]]);
            }
        }
        int inA = net[terminalIndices.get(self)[port]];
        int inB = net[terminalIndices.get(self)[port + 1]];
        boolean[] connected = new boolean[blocks.size()];
        java.util.Arrays.fill(connected, true);
        for (int removed : links.keySet()) {
            java.util.Set<Integer> reached = new java.util.HashSet<>();
            java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
            for (int start : new int[]{inA, inB}) {
                if (start != removed && reached.add(start)) {
                    queue.add(start);
                }
            }
            while (!queue.isEmpty()) {
                for (int next : links.get(queue.poll())) {
                    if (next != removed && reached.add(next)) {
                        queue.add(next);
                    }
                }
            }
            for (int i = 0; i < connected.length; i++) {
                int[] t = terminalIndices.get(i);
                int p = portOf.applyAsInt(i);
                connected[i] &= t.length >= p + 2 && net[t[p]] != net[t[p + 1]]
                    && (reached.contains(net[t[p]]) || reached.contains(net[t[p + 1]]));
            }
        }
        List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < connected.length; i++) {
            if (connected[i] || i == self) {
                out.add(i);
            }
        }
        return out;
    }

    private static int[] galvanicComponents(int nodeCount, List<int[]> terminals, List<Conductor> conductors) {
        int[] parent = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            parent[i] = i;
        }
        for (Conductor conductor : conductors) {
            GridManager.union(parent, conductor.nodeA(), conductor.nodeB());
        }
        for (int[] t : terminals) {
            for (int pair = 0; pair + 1 < t.length; pair += 2) {
                GridManager.union(parent, t[pair], t[pair + 1]);
            }
        }
        for (int i = 0; i < nodeCount; i++) {
            parent[i] = GridManager.find(parent, i);
        }
        return parent;
    }

    void setAir(Function<BlockPos, AmbientTemperature.Air> air, double dayWave) {
        elementAir = blocks.stream().map(block -> air.apply(block.getBlockPos())).toArray(AmbientTemperature.Air[]::new);
        conductorAir = conductors.stream().map(c -> c instanceof CableConductorAdapter cable
            ? air.apply(cable.breakCandidate()) : null).toArray(AmbientTemperature.Air[]::new);
        updateAir(dayWave);
    }

    /** Moves the air around every device and cable to the present hour. */
    void updateAir(double dayWave) {
        for (int i = 0; i < elementAir.length; i++) {
            elementAmbient[i] = elementAir[i].at(dayWave);
            elements.get(i).setAmbientC(elementAmbient[i]);
        }
        for (int i = 0; i < conductorAir.length; i++) {
            if (conductors.get(i) instanceof CableConductorAdapter cable) {
                cable.setAmbient(conductorAir[i].at(dayWave));
            }
        }
    }

    BlockPos nodePosition(int node) {
        return nodePositions[node];
    }

    /** Air temperature around the block at {@code pos}. */
    public double ambientC(BlockPos pos) {
        Integer index = elementIndex.get(pos);
        return index == null ? GridConstants.AMBIENT_C : elementAmbient[index];
    }

    /** Reading at the cable or bare terminal at {@code pos}; null where there is none, or before the first solve. */
    public PointReading reading(BlockPos pos) {
        Integer node = nodeIndex.get(pos);
        Complex[] solution = kernel.getLastSolution();
        if (node == null || solution == null) {
            return null;
        }
        double amps = 0.0;
        double hottest = Double.NEGATIVE_INFINITY;
        for (Conductor conductor : conductors) {
            if (conductor.nodeA() == node || conductor.nodeB() == node) {
                amps = Math.max(amps, kernel.conductorCurrent(conductor).magnitude());
                hottest = Math.max(hottest, conductor.temperature());
            }
        }
        int circuit = galvanicComponents[node];
        AcFeed ac = acFeeds.get(circuit);
        return new PointReading(solution[node], amps, hottest > Double.NEGATIVE_INFINITY ? hottest : GridConstants.AMBIENT_C,
            ac != null ? ac.frequencyHz() : 0.0, ac != null ? ac.waveform() : Waveform.DC, nodePositions[circuit]);
    }

    public int nodeCount() {
        return nodeCount;
    }

    public boolean fallbackActive() {
        return fallbackActive;
    }

    public void setFallbackActive(boolean fallbackActive) {
        this.fallbackActive = fallbackActive;
    }

    /** Result of the most recent {@code kernel.tick()} on this island; null before the first tick. */
    public ElectricalKernel.KernelSolveResult lastSolveResult() {
        return lastSolveResult;
    }

    public void setLastSolveResult(ElectricalKernel.KernelSolveResult result) {
        this.lastSolveResult = result;
    }
}
