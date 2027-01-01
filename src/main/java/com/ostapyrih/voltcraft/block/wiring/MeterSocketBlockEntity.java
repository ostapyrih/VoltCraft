package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Clamps 0 and 1, and behind the meter the live pin 2. */
public class MeterSocketBlockEntity extends OutletBlockEntity implements KernelAttachedBlock, Metering {
    private static final int LIVE_PIN = 2;
    private static final int SYNC_TICKS = 10;
    private static final double[] NO_STATE = {};
    private final MeteringElement meter = new MeteringElement();
    private double shownWatts;
    private double shownWattHours;

    public MeterSocketBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.METER_SOCKET, pos, state);
    }

    public double watts() {
        return level != null && level.isClientSide() ? shownWatts : meter.watts();
    }

    public double wattHours() {
        return meter.wattHours();
    }

    public double volts() {
        return meter.volts();
    }

    public double amps() {
        return meter.amps();
    }

    void reset() {
        meter.setWattHours(0.0);
        sync();
    }

    @Override
    public int outletNode(int outlet, int pin) {
        return pin == 0 ? LIVE_PIN : pin;
    }

    @Override
    public ElectricalElement getElement() {
        return meter;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos neutral = WireNodes.host(worldPosition, 1);
        return new BlockPos[]{WireNodes.host(worldPosition, 0), WireNodes.host(worldPosition, LIVE_PIN), neutral, neutral};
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
        return false;
    }

    @Override
    public double[] getStateArray() {
        return NO_STATE;
    }

    @Override
    public void setStateArray(double[] state) {
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        meter.count();
        if ((world.getGameTime() + worldPosition.hashCode()) % SYNC_TICKS == 0
            && (Math.round(shownWatts) != Math.round(meter.watts()) || shownWattHours != meter.wattHours())) {
            sync();
        }
    }

    private void sync() {
        shownWatts = meter.watts();
        shownWattHours = meter.wattHours();
        setChanged();
        if (level instanceof ServerLevel world) {
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("wattHours", meter.wattHours());
        tag.putDouble("watts", shownWatts);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        meter.setWattHours(tag.getDouble("wattHours"));
        shownWatts = tag.getDouble("watts");
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }
}
