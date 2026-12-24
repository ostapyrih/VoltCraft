package com.ostapyrih.voltcraft.simulation.grid;

import com.ostapyrih.voltcraft.simulation.core.Conductor;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.block.cable.ConductorType;
import net.minecraft.core.BlockPos;

/**
 * Kernel {@link Conductor} implementation wrapping one mechanical cable-adjacency branch.
 *
 * <p>Resistance policy (documented choice):</p>
 * <ul>
 *   <li>cable-to-cable and cable-to-terminal branches use {@code cableR}: the
 *       {@link ConductorType#getBaseResistance()} of the known cable endpoint(s)
 *       (average when both endpoints are known cables of different gauges), or
 *       {@link #DEFAULT_CABLE_R_OHM} ({@code 0.001} ohm) when no endpoint carries
 *       a known type (e.g. terminal-side stubs in tests).</li>
 * </ul>
 *
 * <p>Thermal defaults come from the cable's {@link ConductorType} when known,
 * otherwise copper-ish fallbacks ({@link #DEFAULT_HEAT_CAPACITY_J_PER_K},
 * {@link #DEFAULT_COOLING_COEFF_W_PER_K}, {@link #DEFAULT_MELTING_TEMP_C}).</p>
 */
public final class CableConductorAdapter implements Conductor {
    /** Fallback per-adjacency cable resistance when no endpoint type is known. */
    public static final double DEFAULT_CABLE_R_OHM = 0.001;

    public static final double DEFAULT_HEAT_CAPACITY_J_PER_K = 10.0;
    public static final double DEFAULT_COOLING_COEFF_W_PER_K = 0.2;
    public static final double DEFAULT_MELTING_TEMP_C = 1085.0;

    private final int nodeA;
    private final int nodeB;
    private final double resistance;
    private final double tempCoefficient;
    private double temperature;
    private final double heatCapacity;
    private final double coolingCoeff;
    private final double meltingTemp;
    private final BlockPos posA;
    private final BlockPos posB;
    private final BlockPos breakCandidate;
    private double ambient;
    private Path path = Path.CIRCUIT;

    /** What the conductor belongs to. Only {@link #CIRCUIT} carries current while nothing is wrong. */
    public enum Path {
        CIRCUIT,
        /** Earth wires and cores, rods, and the link from a source's neutral to its frame. */
        EARTH,
        /** A fault or an earth wire on a conductor: whatever flows from node A here is missing in the circuit. */
        LEAK
    }

    private CableConductorAdapter(
        int nodeA,
        int nodeB,
        double resistance,
        double tempCoefficient,
        double heatCapacity,
        double coolingCoeff,
        double meltingTemp,
        BlockPos posA,
        BlockPos posB,
        BlockPos breakCandidate,
        double ambient
    ) {
        this.nodeA = nodeA;
        this.nodeB = nodeB;
        this.resistance = resistance;
        this.tempCoefficient = tempCoefficient;
        this.temperature = ambient;
        this.ambient = ambient;
        this.heatCapacity = heatCapacity;
        this.coolingCoeff = coolingCoeff;
        this.meltingTemp = meltingTemp;
        this.posA = posA;
        this.posB = posB;
        this.breakCandidate = breakCandidate;
    }

    /** Resolves the per-adjacency cable resistance for a known (possibly null) type. */
    public static double cableResistance(ConductorType type) {
        return type != null ? type.getBaseResistance() : DEFAULT_CABLE_R_OHM;
    }

    /**
     * Cable-involved branch (cable-to-cable or cable-to-terminal). {@code length} in blocks
     * scales mass and cooling surface; {@code resistance} is that of the whole branch.
     */
    public static CableConductorAdapter cableLink(
        int nodeA,
        int nodeB,
        double resistance,
        ConductorType typeHint,
        BlockPos posA,
        BlockPos posB,
        BlockPos cablePosToBreak,
        double length,
        double ambient
    ) {
        double heatCapacity = typeHint != null ? typeHint.getHeatCapacity() : DEFAULT_HEAT_CAPACITY_J_PER_K;
        double cooling = typeHint != null ? typeHint.getCoolingRate() : DEFAULT_COOLING_COEFF_W_PER_K;
        double alpha = typeHint != null ? typeHint.getTempCoefficient() : 0.0;
        // Whichever gives in first: an insulated cable fails long before its metal melts.
        double melting = typeHint != null ? Math.min(typeHint.getMaxInsulationTemp(), typeHint.getMeltingTemp()) : DEFAULT_MELTING_TEMP_C;
        return new CableConductorAdapter(nodeA, nodeB, resistance, alpha, heatCapacity * length, cooling * length, melting,
            posA, posB, cablePosToBreak != null ? cablePosToBreak.immutable() : posA.immutable(), ambient);
    }

    /** A resistance that neither heats up nor burns: soil, wet insulation, a frame. */
    static CableConductorAdapter fixed(int nodeA, int nodeB, double resistance, BlockPos posA, BlockPos posB, double ambient) {
        return new CableConductorAdapter(nodeA, nodeB, resistance, 0.0, 1e12, 1.0, Double.MAX_VALUE, posA, posB, posA, ambient);
    }

    CableConductorAdapter on(Path path) {
        this.path = path;
        return this;
    }

    public Path path() {
        return path;
    }

    static boolean isCircuit(Conductor conductor) {
        return !(conductor instanceof CableConductorAdapter cable) || cable.path == Path.CIRCUIT;
    }

    @Override
    public int nodeA() {
        return nodeA;
    }

    @Override
    public int nodeB() {
        return nodeB;
    }

    /** Resistance at the present temperature: {@code R0 * (1 + alpha * (T - 20 C))}. */
    @Override
    public double resistance() {
        return resistance * (1.0 + tempCoefficient * (temperature - GridConstants.AMBIENT_C));
    }

    @Override
    public double temperature() {
        return temperature;
    }

    @Override
    public void setTemperature(double celsius) {
        this.temperature = celsius;
    }

    @Override
    public double ambient() {
        return ambient;
    }

    void setAmbient(double celsius) {
        this.ambient = celsius;
    }

    @Override
    public double heatCapacity() {
        return heatCapacity;
    }

    @Override
    public double coolingCoeff() {
        return coolingCoeff;
    }

    @Override
    public double meltingTemp() {
        return meltingTemp;
    }

    public BlockPos posA() {
        return posA;
    }

    public BlockPos posB() {
        return posB;
    }

    /** World position to queue for breaking when this conductor melts. */
    public BlockPos breakCandidate() {
        return breakCandidate;
    }
}
