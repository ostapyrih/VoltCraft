package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.electrical.Waveform;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.entity.switchgear.ProtectionEvents;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.electrical.BreakerElement;
import com.ostapyrih.voltcraft.simulation.electrical.PhaseCut;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.IslandContext;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.ShockHazard;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A transformer without a coil: as much power goes in as comes out, at a lower voltage with a cut wave. It works
 * from whichever side the current comes.
 */
public class DimmerBlockEntity extends FixtureBlockEntity implements KernelAttachedBlock, ElectricalElement {
    public static final double MAX_WATTS = 300.0;
    private static final double LOSS_OHMS = 0.05;
    /** The electronics give way to a short circuit at once. */
    private static final double MAX_AMPS = 13.0;
    private static final int LOOK_TICKS = 10;
    private static final double[] NO_STATE = {};

    private enum Feed { UNKNOWN, FROM_A, FROM_B }

    private Feed feed = Feed.UNKNOWN;
    @Nullable
    private IslandContext seen;
    private double watts;
    private double amps;
    private double load;

    public DimmerBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.DIMMER, pos, state);
    }

    public double watts() {
        return watts;
    }

    private boolean isOn() {
        return getBlockState().getValue(DimmerBlock.ON);
    }

    private double share() {
        return getBlockState().getValue(DimmerBlock.LEVEL) / 10.0;
    }

    @Override
    public ElectricalElement getElement() {
        return this;
    }

    /** From line to line, and the neutral it only touches. */
    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos neutral = WireNodes.host(worldPosition, DimmerBlock.NEUTRAL);
        return new BlockPos[]{WireNodes.host(worldPosition, DimmerBlock.LINE_A), WireNodes.host(worldPosition, DimmerBlock.LINE_B), neutral, neutral};
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        TerminalRole[] roles = new TerminalRole[4];
        Arrays.fill(roles, TerminalRole.CONTACT);
        return roles;
    }

    @Override
    public boolean isSeriesDevice() {
        return true;
    }

    @Override
    public int outputTerminal() {
        return 0;
    }

    @Override
    public boolean isPairOpen(int first) {
        return first == 0 && !isOn();
    }

    /** Terminal the dimmed line begins at; -1 while the wave goes through whole. */
    @Override
    public int cutTerminal() {
        return !isOn() || feed == Feed.UNKNOWN || share() >= 1.0 ? -1 : feed == Feed.FROM_A ? 1 : 0;
    }

    @Override
    public Waveform cutShape(Waveform before) {
        return PhaseCut.shape(share(), before);
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    /** Shares of the line before, the line behind and the neutral in the voltage that drives the current. */
    private double[] weights() {
        double ratio = PhaseCut.volts(share());
        return feed == Feed.FROM_A ? new double[]{ratio, -1.0, 1.0 - ratio} : new double[]{-1.0, ratio, 1.0 - ratio};
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        if (!isOn() || feed == Feed.UNKNOWN) {
            return;
        }
        double[] weights = weights();
        for (int i = 0; i < weights.length; i++) {
            for (int k = 0; k < weights.length; k++) {
                y[terminals[i]][terminals[k]] = y[terminals[i]][terminals[k]].add(new Complex(weights[i] * weights[k] / LOSS_OHMS, 0.0));
            }
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        if (!isOn() || feed == Feed.UNKNOWN) {
            amps = 0.0;
            watts = 0.0;
            return;
        }
        double[] weights = weights();
        Complex current = new Complex(0.0, 0.0);
        for (int i = 0; i < weights.length; i++) {
            current = current.add(new Complex(vt[i].re * weights[i] / LOSS_OHMS, vt[i].im * weights[i] / LOSS_OHMS));
        }
        Complex behind = vt[feed == Feed.FROM_A ? 1 : 0].sub(vt[2]);
        amps = current.magnitude();
        watts = behind.magnitude() * amps;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        IslandContext island = GridManager.get(world).getIslandOf(this);
        if (island != seen || (world.getGameTime() + worldPosition.hashCode()) % LOOK_TICKS == 0) {
            seen = island;
            feed = findFeed(island);
        }
        load = isOn() ? BreakerElement.nextThermalLoad(load, watts, MAX_WATTS, GridConstants.DT) : 0.0;
        if (isOn() && (load >= BreakerElement.THERMAL_TRIP_LOAD || amps >= MAX_AMPS)) {
            world.setBlock(worldPosition, getBlockState().setValue(DimmerBlock.ON, false), Block.UPDATE_ALL);
            VoltcraftSounds.play(world, worldPosition, VoltcraftSounds.BREAKER_TRIP);
            ProtectionEvents.post(world, worldPosition, true);
        }
    }

    /** A line both sides of which are fed needs no dimmer; then it stays as it was. */
    private Feed findFeed(@Nullable IslandContext island) {
        if (island == null) {
            return Feed.UNKNOWN;
        }
        int[] nodes = island.terminalIndices().get(island.elementIndex().get(worldPosition));
        boolean a = ShockHazard.isFed(island, nodes[0], this, 0);
        boolean b = ShockHazard.isFed(island, nodes[1], this, 0);
        return a == b ? feed : a ? Feed.FROM_A : Feed.FROM_B;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }
}
