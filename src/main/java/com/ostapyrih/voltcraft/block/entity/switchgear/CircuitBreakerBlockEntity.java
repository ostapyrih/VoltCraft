package com.ostapyrih.voltcraft.block.entity.switchgear;

import com.ostapyrih.voltcraft.block.VoltcraftBlocks;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.ProtectiveDevice;
import com.ostapyrih.voltcraft.simulation.grid.Selectivity;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.switchgear.CircuitBreakerBlock;
import com.ostapyrih.voltcraft.simulation.electrical.BreakerElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Thermal-magnetic circuit-breaker kernel adapter.
 * Untripped stamps series admittance; tripped stamps open circuit. The discrete phase
 * reads last tick's series current, advances the thermal load and trips the block when
 * {@link BreakerElement#shouldTrip} says so (one-tick sense delay, like the fuse).
 */
public class CircuitBreakerBlockEntity extends BlockEntity implements ProtectiveDevice {
    /** Residual current of the version for a house, as all that protect people have. */
    private static final double LEAKAGE_LIMIT_A = 0.03;
    private final Selectivity selectivity = new Selectivity(1);

    private final double[] telemetryCell = new double[1];
    private boolean tripped = BreakerElement.DEFAULT_TRIPPED;
    private double thermalLoad;
    private boolean legacyNodeChecked;

    private final ElectricalElement element = new BreakerElement(this::isTripped, telemetryCell);

    public CircuitBreakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public CircuitBreakerBlockEntity(BlockPos pos, BlockState state) {
        this(VoltcraftBlockEntityTypes.CIRCUIT_BREAKER_BLOCK_ENTITY, pos, state);
    }

    public boolean isTripped() {
        return tripped;
    }

    public boolean isClosed() {
        return !tripped;
    }

    public double getLastCurrentAmps() {
        return telemetryCell[0];
    }

    public double getThermalLoad() {
        return thermalLoad;
    }

    public void setTripped(boolean tripped) {
        if (this.tripped != tripped) {
            ProtectionEvents.post(level, worldPosition, tripped);
        }
        this.tripped = tripped;
        if (!tripped) {
            this.thermalLoad = 0.0;
            this.telemetryCell[0] = 0.0;
        }
        setChanged();
    }

    /** Clears a latched trip. */
    public void reset() {
        setTripped(false);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public TerminalRole[] getTerminalRoles() {
        return new TerminalRole[]{TerminalRole.CONTACT, TerminalRole.CONTACT};
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        return BreakerElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, CircuitBreakerBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return BreakerElement.snapshotState();
    }

    @Override
    public void setStateArray(double[] state) {
        BreakerElement.checkState(state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return tripped ? DeviceFault.TRIPPED : DeviceFault.NONE;
    }

    @Override
    public boolean isSeriesDevice() {
        return true;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        if (!legacyNodeChecked) {
            legacyNodeChecked = true;
            SwitchgearMigration.dropLegacyNode(world, worldPosition);
        }
        if (tripped) {
            thermalLoad = 0.0;
            return;
        }
        double current = telemetryCell[0];
        thermalLoad = BreakerElement.nextThermalLoad(thermalLoad, current, GridConstants.DT);
        if (BreakerElement.shouldTrip(thermalLoad, current) && !selectivity.waits(world, this, 0)) {
            trip(world);
        }
    }

    public void trip(ServerLevel world) {
        setTripped(true);
        if (getBlockState().getBlock() instanceof CircuitBreakerBlock block) {
            block.showTrip(world, worldPosition, getBlockState());
        }
    }

    @Override
    public boolean wantsToTrip(int pair) {
        return BreakerElement.shouldTrip(BreakerElement.nextThermalLoad(thermalLoad, telemetryCell[0], GridConstants.DT), telemetryCell[0]);
    }

    /** Whether it also opens on current that comes back past it, through a body and the ground. */
    @Override
    public double leakageLimit(int pair) {
        return getBlockState().is(VoltcraftBlocks.RESIDUAL_CURRENT_BREAKER) ? LEAKAGE_LIMIT_A : 0.0;
    }

    @Override
    public void tripByLeakage(ServerLevel world, int pair) {
        trip(world);
    }

    public void writeStateData(CompoundTag view) {
        BreakerElement.writeNbt(view, tripped);
    }

    public void readStateData(CompoundTag view) {
        this.tripped = BreakerElement.readNbtTripped(view);
    }

    @Override
    protected void saveAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.saveAdditional(view, registries);
        writeStateData(view);
    }

    @Override
    protected void loadAdditional(CompoundTag view, HolderLookup.Provider registries) {
        super.loadAdditional(view, registries);
        readStateData(view);
    }
}
