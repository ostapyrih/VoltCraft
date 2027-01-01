package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.sound.VoltcraftSounds;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.entity.switchgear.ProtectionEvents;
import com.ostapyrih.voltcraft.simulation.core.Complex;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.core.Stamps;
import com.ostapyrih.voltcraft.simulation.electrical.BreakerElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.ProtectiveDevice;
import com.ostapyrih.voltcraft.simulation.grid.Selectivity;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The four breakers of a panel: 32 A for the house, 16 A for each group. */
public class PanelBlockEntity extends FixtureBlockEntity implements ProtectiveDevice, ElectricalElement {
    public static final double[] RATED_AMPS = {BreakerElement.RATED_CURRENT_A, 16.0, 16.0, 16.0};
    private static final double[] NO_STATE = {};

    private final double[] amps = new double[RATED_AMPS.length];
    private static final String KEY_TRIPPED = "tripped";
    /** Opened by itself and not switched on since. */
    private final boolean[] tripped = new boolean[RATED_AMPS.length];
    private final double[] loads = new double[RATED_AMPS.length];
    private final Selectivity selectivity = new Selectivity(RATED_AMPS.length);

    public PanelBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.PANEL, pos, state);
    }

    public double amps(int breaker) {
        return amps[breaker];
    }

    private boolean isClosed(int breaker) {
        return getBlockState().getValue(PanelBlock.BREAKERS.get(breaker));
    }

    @Override
    public ElectricalElement getElement() {
        return this;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos[] out = new BlockPos[2 * RATED_AMPS.length];
        for (int i = 0; i < RATED_AMPS.length; i++) {
            out[2 * i] = WireNodes.host(worldPosition, i == 0 ? PanelBlock.SUPPLY : PanelBlock.BUS);
            out[2 * i + 1] = WireNodes.host(worldPosition, i == 0 ? PanelBlock.BUS : PanelBlock.GROUPS + i - 1);
        }
        return out;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        TerminalRole[] roles = new TerminalRole[2 * RATED_AMPS.length];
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
        return !isClosed(first / 2);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return DeviceFault.NONE;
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
        return 2 * RATED_AMPS.length;
    }

    @Override
    public int stateCount() {
        return 0;
    }

    @Override
    public void stamp(Complex[][] y, Complex[] in, int[] terminals, Complex[] v, double[] state, double omega) {
        for (int i = 0; i < RATED_AMPS.length; i++) {
            if (isClosed(i)) {
                Stamps.admittance(y, terminals[2 * i], terminals[2 * i + 1], new Complex(1.0 / BreakerElement.R_CLOSED_OHM, 0.0));
            }
        }
    }

    @Override
    public void derivatives(double[] dxdt, double[] state, Complex[] vt, Complex[] it) {
        for (int i = 0; i < RATED_AMPS.length; i++) {
            amps[i] = isClosed(i) ? vt[2 * i].sub(vt[2 * i + 1]).magnitude() / BreakerElement.R_CLOSED_OHM : 0.0;
        }
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        for (int i = 0; i < RATED_AMPS.length; i++) {
            if (tripped[i] && isClosed(i)) {
                tripped[i] = false;
                ProtectionEvents.post(world, worldPosition, false);
            }
            loads[i] = isClosed(i) ? BreakerElement.nextThermalLoad(loads[i], amps[i], RATED_AMPS[i], GridConstants.DT) : 0.0;
            if (isClosed(i) && BreakerElement.shouldTrip(loads[i], amps[i], RATED_AMPS[i]) && !selectivity.waits(world, this, i)) {
                world.setBlock(worldPosition, getBlockState().setValue(PanelBlock.BREAKERS.get(i), false), Block.UPDATE_ALL);
                VoltcraftSounds.play(world, worldPosition, VoltcraftSounds.BREAKER_TRIP);
                tripped[i] = true;
                ProtectionEvents.post(world, worldPosition, true);
            }
        }
    }

    @Override
    public boolean wantsToTrip(int pair) {
        return BreakerElement.shouldTrip(BreakerElement.nextThermalLoad(loads[pair], amps[pair], RATED_AMPS[pair], GridConstants.DT),
            amps[pair], RATED_AMPS[pair]);
    }

    @Override
    public double leakageLimit(int pair) {
        return 0.0;
    }

    @Override
    public void tripByLeakage(ServerLevel world, int pair) {
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int i = 0; i < tripped.length; i++) {
            tag.putBoolean(KEY_TRIPPED + i, tripped[i]);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int i = 0; i < tripped.length; i++) {
            tripped[i] = tag.getBoolean(KEY_TRIPPED + i);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }
}
