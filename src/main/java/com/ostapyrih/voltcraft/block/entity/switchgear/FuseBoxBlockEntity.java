package com.ostapyrih.voltcraft.block.entity.switchgear;

import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.core.GridConstants;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.switchgear.FuseBoxBlock;
import com.ostapyrih.voltcraft.simulation.electrical.FuseElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sacrificial cartridge-fuse kernel adapter.
 * Intact stamps series admittance {@code 1 / R_FUSE_OHM}; blown stamps open circuit.
 * Kernel state is {@code [temperatureC, integrity]}; the discrete phase latches
 * {@code blown} once integrity is depleted, with a one-tick sense delay.
 */
public class FuseBoxBlockEntity extends BlockEntity implements KernelAttachedBlock {



    private final double[] stateArray = FuseElement.newStateArray();
    private final double[] telemetryCell = new double[1];
    private static final String KEY_RATING = "ratedAmps";
    private static final String KEY_AWAITS = "awaitsCartridge";
    private int ratedAmps = (int) FuseElement.RATED_CURRENT_A;
    private boolean blown;
    /** A cartridge has blown and no new one was fitted since. */
    private boolean awaitsCartridge;
    private boolean legacyNodeChecked;

    private final ElectricalElement element = new FuseElement(this::isOpen, () -> ratedAmps, telemetryCell);

    public FuseBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public FuseBoxBlockEntity(BlockPos pos, BlockState state) {
        this(VoltcraftBlockEntityTypes.FUSE_BOX_BLOCK_ENTITY, pos, state);
    }

    public boolean isBlown() {
        return blown;
    }

    /** Blown, or no cartridge in the box. */
    public boolean isOpen() {
        return blown || !getBlockState().getValue(FuseBoxBlock.HAS_FUSE);
    }

    public boolean isClosed() {
        return !isOpen();
    }

    public int getRatedAmps() {
        return ratedAmps;
    }

    /** Fits a new cartridge at ambient temperature. */
    public void fitFuse(int amps) {
        if (awaitsCartridge) {
            awaitsCartridge = false;
            ProtectionEvents.post(level, worldPosition, false);
        }
        this.ratedAmps = amps;
        renew();
    }

    /** The cartridge was pulled out; after a blown one the circuit still waits for another. */
    public void pullFuse() {
        renew();
    }

    private void renew() {
        this.blown = false;
        this.stateArray[FuseElement.STATE_TEMP] = GridConstants.AMBIENT_C;
        this.stateArray[FuseElement.STATE_INTEGRITY] = 1.0;
        setChanged();
    }

    public double getLastCurrentAmps() {
        return telemetryCell[0];
    }

    public double getTemperatureCelsius() {
        return stateArray[FuseElement.STATE_TEMP];
    }

    public double getIntegrity() {
        return stateArray[FuseElement.STATE_INTEGRITY];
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
        return FuseElement.resolveTerminals(worldPosition, readFacing());
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, FuseBoxBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return FuseElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        FuseElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return isOpen() ? DeviceFault.TRIPPED : DeviceFault.NONE;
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
        if (FuseElement.blowCheck(stateArray[FuseElement.STATE_INTEGRITY], blown) && !blown) {
            blown = true;
            awaitsCartridge = true;
            ProtectionEvents.post(world, worldPosition, true);
            setChanged();
            if (getBlockState().getBlock() instanceof FuseBoxBlock block) {
                block.showBlow(world, worldPosition, getBlockState());
            }
        }
    }

    public void writeStateData(CompoundTag view) {
        FuseElement.writeNbt(view, stateArray[FuseElement.STATE_TEMP], stateArray[FuseElement.STATE_INTEGRITY], blown);
        view.putInt(KEY_RATING, ratedAmps);
        view.putBoolean(KEY_AWAITS, awaitsCartridge);
    }

    public void readStateData(CompoundTag view) {
        FuseElement.assignState(stateArray, FuseElement.readNbtState(view));
        this.blown = FuseElement.readNbtBlown(view);
        this.awaitsCartridge = blown || view.getBoolean(KEY_AWAITS);
        if (view.getInt(KEY_RATING) > 0) {
            this.ratedAmps = view.getInt(KEY_RATING);
        }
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
