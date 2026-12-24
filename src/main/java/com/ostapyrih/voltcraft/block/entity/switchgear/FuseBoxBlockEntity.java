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
    private boolean blown;
    private boolean legacyNodeChecked;

    private final ElectricalElement element = new FuseElement(this::isBlown, telemetryCell);

    public FuseBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public FuseBoxBlockEntity(BlockPos pos, BlockState state) {
        this(VoltcraftBlockEntityTypes.FUSE_BOX_BLOCK_ENTITY, pos, state);
    }

    public boolean isBlown() {
        return blown;
    }

    public boolean isClosed() {
        return !blown;
    }

    /** Restores an intact fuse at ambient temperature. */
    public void replaceFuse() {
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
        return blown ? DeviceFault.TRIPPED : DeviceFault.NONE;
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
            setChanged();
            if (getBlockState().getBlock() instanceof FuseBoxBlock block) {
                block.showBlow(world, worldPosition, getBlockState());
            }
        }
    }

    public void writeStateData(CompoundTag view) {
        FuseElement.writeNbt(view, stateArray[FuseElement.STATE_TEMP], stateArray[FuseElement.STATE_INTEGRITY], blown);
    }

    public void readStateData(CompoundTag view) {
        FuseElement.assignState(stateArray, FuseElement.readNbtState(view));
        this.blown = FuseElement.readNbtBlown(view);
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
