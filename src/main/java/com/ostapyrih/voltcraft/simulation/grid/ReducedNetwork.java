package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.Conductor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * The cable network as its devices see it.
 *
 * <p>Cables are plain resistors, so every node without a device can be removed from the
 * equations before the solver starts: its star of conductances {@code g1..gn} is replaced by
 * {@code gi * gj / (g1 + .. + gn)} between each pair of neighbours (star-mesh transform). For
 * a straight run that is resistors in series, for a dead end it is nothing, and for a field of
 * cables it leaves the exact equivalent between the terminals. {@link #expand} walks back and
 * gives each removed node the average of its neighbours weighted by conductance. Everything is
 * added and divided, never subtracted, so no accuracy is lost.</p>
 *
 * <p>The order of removal (fewest neighbours first) depends on topology only and is worked out
 * once; {@link #refresh} repeats the arithmetic for every solve, since resistance follows
 * temperature. Every conductor keeps its own resistance, temperature and melting point.</p>
 */
final class ReducedNetwork {
    /** Removal of {@code node}: its neighbours, the links to them, and the link each pair of them adds to. */
    private record Removal(int node, int[] neighbours, int[] links, int[] pairLinks) {
    }

    private final List<Conductor> conductors;
    private final int fullCount;
    /** Full index of every reduced node. */
    private final int[] kept;
    /** Reduced index of every full node, or -1. */
    private final int[] reducedIndex;
    /** Lowest node of the cable net of every full node; always kept. */
    private final int[] netRoot;
    private final List<Removal> removals = new ArrayList<>();
    /** Link of every conductor, or -1 for one that starts and ends on the same node. */
    private final int[] conductorLink;
    /** Links that survive between reduced nodes. */
    private final int[] remaining;
    private final int[] remainingA;
    private final int[] remainingB;
    /** Conductance per link. */
    private final double[] conductance;

    ReducedNetwork(int nodeCount, List<Conductor> conductors, List<int[]> terminals) {
        this.fullCount = nodeCount;
        this.conductors = conductors;
        this.conductorLink = new int[conductors.size()];
        int[] net = new int[nodeCount];
        // Neighbour to link, sorted so that the result never depends on hashing.
        List<Map<Integer, Integer>> links = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            net[i] = i;
            links.add(new TreeMap<>());
        }
        int linkCount = 0;
        for (int c = 0; c < conductorLink.length; c++) {
            int a = conductors.get(c).nodeA();
            int b = conductors.get(c).nodeB();
            if (a == b) {
                conductorLink[c] = -1;
                continue;
            }
            GridManager.union(net, a, b);
            Integer link = links.get(a).get(b);
            if (link == null) {
                link = linkCount++;
                links.get(a).put(b, link);
                links.get(b).put(a, link);
            }
            conductorLink[c] = link;
        }
        boolean[] keep = new boolean[nodeCount];
        for (int[] t : terminals) {
            for (int node : t) {
                keep[node] = true;
            }
        }
        // The lowest node of a cable net can become the 0 V reference and must stay.
        for (int i = 0; i < nodeCount; i++) {
            net[i] = GridManager.find(net, i);
            keep[net[i]] = true;
        }
        this.netRoot = net;

        PriorityQueue<int[]> queue = new PriorityQueue<>((x, y) ->
            x[0] != y[0] ? Integer.compare(x[0], y[0]) : Integer.compare(x[1], y[1]));
        for (int i = 0; i < nodeCount; i++) {
            if (!keep[i]) {
                queue.add(new int[]{links.get(i).size(), i});
            }
        }
        while (!queue.isEmpty()) {
            int[] next = queue.poll();
            int node = next[1];
            Map<Integer, Integer> star = links.get(node);
            if (star == null || star.size() != next[0]) {
                continue; // Removed already, or queued again with its new neighbour count.
            }
            int n = star.size();
            int[] neighbours = new int[n];
            int[] starLinks = new int[n];
            int k = 0;
            for (Map.Entry<Integer, Integer> entry : star.entrySet()) {
                neighbours[k] = entry.getKey();
                starLinks[k++] = entry.getValue();
            }
            links.set(node, null);
            int[] pairLinks = new int[n * (n - 1) / 2];
            int p = 0;
            for (int i = 0; i < n; i++) {
                Map<Integer, Integer> own = links.get(neighbours[i]);
                own.remove(node);
                for (int j = 0; j < i; j++) {
                    Integer link = own.get(neighbours[j]);
                    if (link == null) {
                        link = linkCount++;
                        own.put(neighbours[j], link);
                        links.get(neighbours[j]).put(neighbours[i], link);
                    }
                    pairLinks[p++] = link;
                }
            }
            for (int neighbour : neighbours) {
                if (!keep[neighbour]) {
                    queue.add(new int[]{links.get(neighbour).size(), neighbour});
                }
            }
            removals.add(new Removal(node, neighbours, starLinks, pairLinks));
        }

        this.reducedIndex = new int[nodeCount];
        Arrays.fill(reducedIndex, -1);
        List<Integer> keptNodes = new ArrayList<>();
        for (int i = 0; i < nodeCount; i++) {
            if (keep[i]) {
                reducedIndex[i] = keptNodes.size();
                keptNodes.add(i);
            }
        }
        this.kept = toArray(keptNodes);
        List<Integer> left = new ArrayList<>();
        List<Integer> leftA = new ArrayList<>();
        List<Integer> leftB = new ArrayList<>();
        for (int a : kept) {
            for (Map.Entry<Integer, Integer> entry : links.get(a).entrySet()) {
                if (entry.getKey() > a) {
                    left.add(entry.getValue());
                    leftA.add(reducedIndex[a]);
                    leftB.add(reducedIndex[entry.getKey()]);
                }
            }
        }
        this.remaining = toArray(left);
        this.remainingA = toArray(leftA);
        this.remainingB = toArray(leftB);
        this.conductance = new double[linkCount];
    }

    private static int[] toArray(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    int nodeCount() {
        return kept.length;
    }

    /** Resistors between reduced nodes. */
    int linkCount() {
        return remaining.length;
    }

    int linkStart(int link) {
        return remainingA[link];
    }

    int linkEnd(int link) {
        return remainingB[link];
    }

    double linkConductance(int link) {
        return conductance[remaining[link]];
    }

    /** Reduced indices of the given full nodes, all of which must have been kept. */
    int[] map(int[] fullNodes) {
        int[] out = new int[fullNodes.length];
        for (int k = 0; k < out.length; k++) {
            out[k] = reducedIndex[fullNodes[k]];
        }
        return out;
    }

    int reducedIndex(int fullNode) {
        return reducedIndex[fullNode];
    }

    /** Reduced index of a kept node on the same cable net. */
    int representative(int fullNode) {
        return reducedIndex[netRoot[fullNode]];
    }

    /** Reads the present resistances; call before stamping and expanding. */
    void refresh() {
        Arrays.fill(conductance, 0.0);
        for (int c = 0; c < conductorLink.length; c++) {
            if (conductorLink[c] >= 0) {
                conductance[conductorLink[c]] +=
                    1.0 / Math.max(conductors.get(c).resistance(), ElectricalKernel.MIN_CONDUCTOR_R_OHM);
            }
        }
        for (Removal removal : removals) {
            int[] star = removal.links();
            double total = 0.0;
            for (int link : star) {
                total += conductance[link];
            }
            int p = 0;
            for (int i = 1; i < star.length; i++) {
                double share = conductance[star[i]] / total;
                for (int j = 0; j < i; j++) {
                    conductance[removal.pairLinks()[p++]] += share * conductance[star[j]];
                }
            }
        }
    }

    Complex[] reduce(Complex[] full) {
        Complex[] out = new Complex[kept.length];
        for (int k = 0; k < out.length; k++) {
            out[k] = full[kept[k]];
        }
        return out;
    }

    /** Voltages of all nodes from those of the kept ones. */
    Complex[] expand(Complex[] reduced) {
        Complex[] full = new Complex[fullCount];
        for (int k = 0; k < kept.length; k++) {
            full[kept[k]] = reduced[k];
        }
        for (int r = removals.size() - 1; r >= 0; r--) {
            Removal removal = removals.get(r);
            double total = 0.0;
            double re = 0.0;
            double im = 0.0;
            for (int k = 0; k < removal.links().length; k++) {
                double g = conductance[removal.links()[k]];
                Complex v = full[removal.neighbours()[k]];
                total += g;
                re += g * v.re;
                im += g * v.im;
            }
            full[removal.node()] = new Complex(re / total, im / total);
        }
        return full;
    }
}
