package com.ostapyrih.voltcraft.simulation.grid;

import org.jetbrains.annotations.Nullable;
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
    /** Without earth wires and leaks. */
    private final List<Conductor> circuitConductors;
    /** Node of the mass of earth, or -1 without a ground rod. */
    private int soil = -1;
    private double omega;
    /** Galvanic component per node: converters couple an island without joining their two sides. */
    private final int[] galvanicComponents;
    private final double[] elementOmega;
    private final int[] outputTerminals;
    private final Waveform[] elementWaveform;
    private final double[] elementAmbient;
    private AmbientTemperature.Air[] elementAir = {};
    private AmbientTemperature.Air[] conductorAir = {};
    private final BlockPos[] nodePositions;
    /** AC networks by galvanic component; a component that is absent is DC. */
    private final Map<Integer, AcFeed> acFeeds = new java.util.HashMap<>();
    /** DC networks with ripple by galvanic component. */
    private final Map<Integer, Waveform> dcWaveforms = new java.util.HashMap<>();
    private final Map<BlockPos, List<KernelAttachedBlock>> inputCircuits = new java.util.HashMap<>();
    private final Map<BlockPos, List<KernelAttachedBlock>> outputCircuits = new java.util.HashMap<>();
    private final int nodeCount;
    private boolean fallbackActive;
    /** Ticks for which two AC sources of different frequency have shared a circuit. */
    private int clashTicks;
    /** Synchroscopes let two lines join while their voltages are less than this apart. */
    private static final double MAX_PHASE_DIFFERENCE = Math.toRadians(20.0);
    /** One tick of grace: a transformer follows a change of its input a tick later. */
    private static final int PHASE_TRIP_TICKS = 2;
    private int phaseClashTicks;
    /** Angle of every running source of the level by position; null leaves the angles to the blocks. */
    @Nullable
    private Map<BlockPos, Double> runningPhases;
    private long startTime;
    private int[] tightNets;
    private java.util.BitSet tightNetsOpen;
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
        this.circuitConductors = conductors.stream().filter(CableConductorAdapter::isCircuit).toList();
        this.omega = omega;
        this.nodeCount = nodeCount;
        this.galvanicComponents = galvanicComponents(nodeCount, terminalIndices, circuitConductors);
        this.outputTerminals = blocks.stream().mapToInt(KernelAttachedBlock::outputTerminal).toArray();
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

    /** Cables and wires of the circuits themselves: earth wires and leaks join circuits without being part of one. */
    public List<Conductor> circuitConductors() {
        return circuitConductors;
    }

    void setSoil(int node) {
        this.soil = node;
    }

    /** RMS voltage between a node and the ground; NaN where nothing ties the circuit to the ground. */
    public double voltsToSoil(int node) {
        return soil < 0 ? Double.NaN : voltsBetween(node, soil);
    }

    /** Whether cables and devices join the two nodes; circuits that meet only in the earth are separate. */
    public boolean isSameCircuit(int nodeA, int nodeB) {
        return galvanicComponents[nodeA] == galvanicComponents[nodeB];
    }

    /** NaN for two nodes that nothing joins. */
    double voltsBetween(int nodeA, int nodeB) {
        Complex[] solution = kernel.getLastSolution();
        return solution != null && kernel.isJoined(nodeA, nodeB) ? solution[nodeA].sub(solution[nodeB]).magnitude() : Double.NaN;
    }

    /** False for the first tick after the network was built anew: no voltage is known then. */
    public boolean isSolved() {
        return kernel.getLastSolution() != null;
    }

    /** RMS voltage between two places; NaN when either is not in this island or nothing joins them. */
    public double voltsAcross(BlockPos a, BlockPos b) {
        Integer nodeA = nodeIndex.get(a);
        Integer nodeB = nodeIndex.get(b);
        return nodeA == null || nodeB == null ? Double.NaN : voltsBetween(nodeA, nodeB);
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
        assignPhases();
        this.omega = GridManager.resolveOmega(blocks);
        this.kernel.setOmega(omega);
        acFeeds.clear();
        boolean mixed = false;
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock block = blocks.get(i);
            int[] terminals = terminalIndices.get(i);
            if (terminals.length > 0 && block.isActiveSource() && block.isACSource()) {
                elements.get(i).setOutputPhase(phaseOf(i));
                AcFeed feed = new AcFeed(block.outputFrequencyHz(), block.outputWaveform());
                AcFeed joined = acFeeds.merge(galvanicComponents[terminals[sourcePort(i)]], feed, AcFeed::joinedBy);
                mixed |= clashes(joined.frequencyHz(), feed.frequencyHz());
            } else {
                elements.get(i).setOutputPhase(0.0);
            }
        }
        mixed |= feedThroughTransformers();
        clashTicks = mixed ? clashTicks + 1 : 0;
        if (clashTicks >= CLASH_TRIP_TICKS) {
            clashTicks = 0;
            tripClashingSources();
        }
        java.util.Set<Integer> outOfStep = sourcesOutOfStep();
        phaseClashTicks = outOfStep.isEmpty() ? 0 : phaseClashTicks + 1;
        if (phaseClashTicks >= PHASE_TRIP_TICKS) {
            phaseClashTicks = 0;
            outOfStep.forEach(i -> blocks.get(i).onFrequencyClash());
        }
        refreshRipple();
        for (int i = 0; i < elementOmega.length; i++) {
            int[] terminals = terminalIndices.get(i);
            AcFeed ac = terminals.length > 0 ? acFeeds.get(galvanicComponents[terminals[0]]) : null;
            elementOmega[i] = ac != null ? 2.0 * Math.PI * ac.frequencyHz() : 0.0;
            elementWaveform[i] = ac != null ? ac.waveform() : terminals.length > 0
                ? dcWaveforms.getOrDefault(galvanicComponents[terminals[0]], Waveform.DC) : Waveform.DC;
        }
        cutWaves();
        this.kernel.setElementOmega(elementOmega);
    }

    /** What hangs behind a dimmer sees its cut wave, although the neutral is that of the whole house. */
    private void cutWaves() {
        for (int i = 0; i < blocks.size(); i++) {
            int from = blocks.get(i).cutTerminal();
            if (from < 0 || elementOmega[i] == 0.0) {
                continue;
            }
            Waveform shape = blocks.get(i).cutShape(elementWaveform[i]);
            boolean[] behind = CircuitProbe.lineBehind(this, terminalIndices.get(i)[from], i);
            for (int k = 0; k < elementWaveform.length; k++) {
                int[] nodes = terminalIndices.get(k);
                if (k != i && nodes.length > 1 && (behind[nodes[0]] || behind[nodes[1]])) {
                    elementWaveform[k] = shape;
                    if (isLinked(k)) {
                        shapeCircuit(galvanicComponents[nodes[2]], shape);
                    }
                }
            }
        }
    }

    /** Gives the other side of a transformer behind a dimmer the cut wave. */
    private void shapeCircuit(int circuit, Waveform shape) {
        acFeeds.computeIfPresent(circuit, (key, feed) -> new AcFeed(feed.frequencyHz(), shape));
        for (int k = 0; k < elementWaveform.length; k++) {
            int[] nodes = terminalIndices.get(k);
            if (nodes.length > 0 && galvanicComponents[nodes[0]] == circuit) {
                elementWaveform[k] = shape;
            }
        }
    }

    private boolean isLinked(int i) {
        return blocks.get(i).isTransformer() && !blocks.get(i).isPairOpen(0);
    }

    /**
     * Carries frequency and wave from the live side of every transformer to the other one.
     *
     * @return whether two sides run at different frequencies
     */
    private boolean feedThroughTransformers() {
        boolean mixed = false;
        boolean changed = true;
        while (changed) {
            changed = false;
            mixed = false;
            for (int i = 0; i < blocks.size(); i++) {
                if (!isLinked(i)) {
                    continue;
                }
                int high = galvanicComponents[terminalIndices.get(i)[0]];
                int low = galvanicComponents[terminalIndices.get(i)[2]];
                AcFeed highFeed = acFeeds.get(high);
                AcFeed lowFeed = acFeeds.get(low);
                if (highFeed != null && lowFeed != null) {
                    mixed |= clashes(highFeed.frequencyHz(), lowFeed.frequencyHz());
                } else if (highFeed != null || lowFeed != null) {
                    acFeeds.put(highFeed != null ? low : high, highFeed != null ? highFeed : lowFeed);
                    changed = true;
                }
            }
        }
        return mixed;
    }

    /** The roughest source of a DC network sets its ripple, capacitors and batteries on the network smooth it. */
    private void refreshRipple() {
        dcWaveforms.clear();
        Map<Integer, double[]> filters = new java.util.HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            int[] terminals = terminalIndices.get(i);
            double farads = blocks.get(i).capacitanceFarads();
            double siemens = 1.0 / blocks.get(i).smoothingOhms();
            if (terminals.length > 0 && (farads > 0.0 || siemens > 0.0)) {
                double[] filter = filters.computeIfAbsent(galvanicComponents[terminals[0]], key -> new double[2]);
                filter[0] += farads;
                filter[1] += siemens;
            }
        }
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock block = blocks.get(i);
            int[] terminals = terminalIndices.get(i);
            if (terminals.length == 0 || !block.isActiveSource() || block.isACSource()) {
                continue;
            }
            int network = galvanicComponents[terminals[sourcePort(i)]];
            double[] filter = filters.getOrDefault(network, new double[2]);
            double ripple = block.outputRipple(filter[0], 1.0 / filter[1]);
            if (ripple > 0.0 && !acFeeds.containsKey(network)) {
                dcWaveforms.merge(network, Waveform.rippled(ripple), (a, b) -> a.ripple() >= b.ripple() ? a : b);
            }
        }
    }

    void setRunningPhases(Map<BlockPos, Double> phases, long gameTime) {
        this.runningPhases = phases;
        this.startTime = gameTime;
    }

    private boolean isRunningAcSource(int i) {
        KernelAttachedBlock block = blocks.get(i);
        return terminalIndices.get(i).length > 0 && block.isActiveSource() && block.isACSource();
    }

    private double phaseOf(int i) {
        KernelAttachedBlock block = blocks.get(i);
        Double running = runningPhases != null && block.ownsPhase() ? runningPhases.get(block.getBlockPos()) : null;
        return running != null ? running : block.outputPhaseRadians();
    }

    /**
     * A source that starts on a live line falls into step with it; one that starts alone starts at
     * an angle of its own, so two lines that grew up apart do not fit together.
     */
    private void assignPhases() {
        if (runningPhases == null) {
            return;
        }
        List<Integer> starting = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            KernelAttachedBlock block = blocks.get(i);
            if (!block.ownsPhase()) {
                continue;
            }
            if (!isRunningAcSource(i)) {
                runningPhases.remove(block.getBlockPos());
            } else if (!runningPhases.containsKey(block.getBlockPos())) {
                starting.add(i);
            }
        }
        for (int i : starting) {
            BlockPos pos = blocks.get(i).getBlockPos();
            Double live = livePhaseFor(i, starting);
            runningPhases.put(pos.immutable(), live != null ? live : startPhase(pos));
        }
    }

    /** Angle at which source {@code i} fits the sources already on its line; null on a dead line. */
    @Nullable
    private Double livePhaseFor(int i, List<Integer> starting) {
        Double sameCircuit = null;
        for (int other = 0; other < blocks.size(); other++) {
            boolean live = other != i && isRunningAcSource(other)
                && (!starting.contains(other) || runningPhases.containsKey(blocks.get(other).getBlockPos()));
            if (!live) {
                continue;
            }
            for (SourcePort own : linkedPorts(i)) {
                for (SourcePort port : sourcePorts(other)) {
                    if (own.a() == port.a() && own.b() == port.b()) {
                        return phaseOf(other) + port.offset() - own.offset();
                    }
                }
            }
            if (sameCircuit == null && galvanicComponents[terminalIndices.get(other)[sourcePort(other)]]
                == galvanicComponents[terminalIndices.get(i)[sourcePort(i)]]) {
                sameCircuit = phaseOf(other);
            }
        }
        return sameCircuit;
    }

    private double startPhase(BlockPos pos) {
        long mixed = (pos.asLong() * 31L + startTime) * 0x9E3779B97F4A7C15L;
        return Math.floorMod(mixed >> 20, 360L) * Math.PI / 180.0;
    }

    /** One output pair of a source: the live and the neutral net it feeds, and its angle against the source's first output. */
    private record SourcePort(int a, int b, double offset) {
    }

    private List<SourcePort> sourcePorts(int i) {
        int[] nets = tightNets();
        int[] t = terminalIndices.get(i);
        double[] offsets = blocks.get(i).outputPhaseOffsets();
        TerminalRole[] roles = blocks.get(i).getTerminalRoles();
        List<SourcePort> out = new java.util.ArrayList<>(offsets.length);
        for (int k = 0; k < offsets.length; k++) {
            int first = sourcePort(i) + 2 * k;
            int live = roles[first].isReturn() ? 1 : 0;
            out.add(new SourcePort(nets[t[first + live]], nets[t[first + 1 - live]], offsets[k]));
        }
        return out;
    }

    /** The same with every line its voltage reaches through transformers. */
    private List<SourcePort> linkedPorts(int i) {
        List<SourcePort> out = new java.util.ArrayList<>(sourcePorts(i));
        int[] nets = tightNets();
        for (int k = 0; k < out.size(); k++) {
            SourcePort port = out.get(k);
            for (int t = 0; t < blocks.size(); t++) {
                if (!isLinked(t)) {
                    continue;
                }
                int[] nodes = terminalIndices.get(t);
                for (int side = 0; side < 4; side += 2) {
                    int live = nets[nodes[side]];
                    int neutral = nets[nodes[side + 1]];
                    int far = 2 - side;
                    SourcePort next = port.a() == live && port.b() == neutral
                        ? new SourcePort(nets[nodes[far]], nets[nodes[far + 1]], port.offset())
                        : port.a() == neutral && port.b() == live
                            ? new SourcePort(nets[nodes[far + 1]], nets[nodes[far]], port.offset()) : null;
                    if (next != null && !out.contains(next)) {
                        out.add(next);
                    }
                }
            }
        }
        return out;
    }

    /** Node groups joined by cables and closed breakers and fuses, where nothing limits a current. */
    private int[] tightNets() {
        java.util.BitSet open = new java.util.BitSet();
        List<int[]> closed = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            if (blocks.get(i).isSeriesDevice()) {
                int[] t = terminalIndices.get(i);
                for (int first = 0; first + 1 < t.length; first += 2) {
                    if (blocks.get(i).isPairOpen(first)) {
                        open.set(8 * i + first / 2);
                    } else {
                        closed.add(new int[]{t[first], t[first + 1]});
                    }
                }
            }
        }
        if (tightNets == null || !open.equals(tightNetsOpen)) {
            tightNets = galvanicComponents(nodeCount, closed, circuitConductors);
            tightNetsOpen = open;
        }
        return tightNets;
    }

    /** Sources wired in parallel whose voltages differ: only the thin wires between them would limit the current. */
    private java.util.Set<Integer> sourcesOutOfStep() {
        java.util.Set<Integer> out = new java.util.TreeSet<>();
        List<Integer> forming = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            if (runningPhases != null && isRunningAcSource(i) && blocks.get(i).isGridForming()) {
                forming.add(i);
            }
        }
        for (int x = 0; x < forming.size(); x++) {
            for (int y = x + 1; y < forming.size(); y++) {
                for (SourcePort a : linkedPorts(forming.get(x))) {
                    for (SourcePort b : sourcePorts(forming.get(y))) {
                        boolean swapped = a.a() == b.b() && a.b() == b.a();
                        if (a.a() == a.b() || !swapped && !(a.a() == b.a() && a.b() == b.b())) {
                            continue;
                        }
                        double angle = phaseOf(forming.get(x)) + a.offset() - phaseOf(forming.get(y)) - b.offset()
                            + (swapped ? Math.PI : 0.0);
                        if (Math.abs(Math.IEEEremainder(angle, 2.0 * Math.PI)) > MAX_PHASE_DIFFERENCE) {
                            out.add(forming.get(x));
                            out.add(forming.get(y));
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Running sources that hold the voltage of the very line the output of the block at {@code pos} feeds. */
    public List<KernelAttachedBlock> gridAtOutputOf(BlockPos pos) {
        return parallelSources(pos, true);
    }

    /** Sources that only push current into that line, the block itself included. */
    public List<KernelAttachedBlock> followersAtOutputOf(BlockPos pos) {
        return parallelSources(pos, false);
    }

    private List<KernelAttachedBlock> parallelSources(BlockPos pos, boolean forming) {
        Integer self = elementIndex.get(pos);
        if (self == null) {
            return List.of();
        }
        List<KernelAttachedBlock> out = new java.util.ArrayList<>();
        List<SourcePort> own = linkedPorts(self);
        for (int i = 0; i < blocks.size(); i++) {
            if (forming && i == self || !isRunningAcSource(i) || blocks.get(i).isGridForming() != forming) {
                continue;
            }
            if (sourcePorts(i).stream().anyMatch(port -> own.stream().anyMatch(mine -> mine.a() != mine.b()
                && (mine.a() == port.a() && mine.b() == port.b() || mine.a() == port.b() && mine.b() == port.a())))) {
                out.add(blocks.get(i));
            }
        }
        return out;
    }

    /** First terminal of the pair a block sources on. */
    private int sourcePort(int block) {
        return outputTerminals[block];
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
        for (int i = 0; i < blocks.size(); i++) {
            if (isLinked(i) && isBetweenFrequencies(i)) {
                for (int first = 0; first < 4; first += 2) {
                    for (int other : circuitOf(i, first, this::sourcePort)) {
                        if (isRunningAcSource(other)) {
                            clashing.add(blocks.get(other));
                        }
                    }
                }
            }
        }
        clashing.stream().distinct().forEach(KernelAttachedBlock::onFrequencyClash);
    }

    private boolean isBetweenFrequencies(int transformer) {
        AcFeed high = acFeeds.get(galvanicComponents[terminalIndices.get(transformer)[0]]);
        AcFeed low = acFeeds.get(galvanicComponents[terminalIndices.get(transformer)[2]]);
        return high != null && low != null && clashes(high.frequencyHz(), low.frequencyHz());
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

    /** Same for the output pair of a converter. */
    public List<KernelAttachedBlock> blocksInOutputCircuit(BlockPos pos) {
        return outputCircuits.computeIfAbsent(pos.immutable(),
            p -> findCircuit(p, elementIndex.containsKey(p) ? sourcePort(elementIndex.get(p)) : 0));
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
        int[] net = galvanicComponents(nodeCount, List.of(), circuitConductors);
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
    /** Current in the busiest cable link at {@code pos}; its sign depends on how the link is laid. */
    Complex busiestCurrent(BlockPos pos) {
        Complex most = Complex.ZERO;
        int node = nodeIndex.getOrDefault(pos, -1);
        for (Conductor conductor : conductors) {
            if (conductor.nodeA() == node || conductor.nodeB() == node) {
                Complex amps = kernel.conductorCurrent(conductor);
                most = amps.magnitude() > most.magnitude() ? amps : most;
            }
        }
        return most;
    }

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
            ac != null ? ac.frequencyHz() : 0.0, ac != null ? ac.waveform() : dcWaveforms.getOrDefault(circuit, Waveform.DC), nodePositions[circuit]);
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
