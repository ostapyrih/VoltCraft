package com.ostapyrih.voltcraft.block.entity.generation;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.ostapyrih.voltcraft.block.entity.BlockEntityFacing;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.generation.HandCrankGeneratorBlock;

import com.ostapyrih.voltcraft.simulation.electrical.CrankElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 100 W hand-crank dynamo kernel adapter (12 V DC).
 * Stamps a Thevenin source scaled by flywheel speed; open circuit when still.
 * Kernel state is {@code [flywheelSpeed, totalEnergyJoules]}; crank strokes arrive
 * via player interaction while spindown runs in kernel derivatives.
 */
public class HandCrankGeneratorBlockEntity extends BlockEntity implements KernelAttachedBlock, Motion.Moving {



    private final double[] stateArray = CrankElement.newStateArray();
    private final double[] telemetryCell = new double[2];

    private final ElectricalElement element;

    private final Motion motion = new Motion();

    public HandCrankGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.HAND_CRANK_GENERATOR_BLOCK_ENTITY, pos, state);
        this.element = new CrankElement(telemetryCell);
    }

    public void crank() {
        this.stateArray[CrankElement.STATE_SPEED] = CrankElement.crankNext(this.stateArray[CrankElement.STATE_SPEED]);
        setChanged();
    }

    public void addSpeed(double delta) {
        this.stateArray[CrankElement.STATE_SPEED] =
            Math.max(0.0, Math.min(1.0, this.stateArray[CrankElement.STATE_SPEED] + delta));
        setChanged();
    }

    public double getFlywheelSpeed() {
        return stateArray[CrankElement.STATE_SPEED];
    }

    public double getLastDrawnCurrent() {
        return telemetryCell[CrankElement.TELE_I];
    }

    public double getTotalEnergyJoules() {
        return stateArray[CrankElement.STATE_ENERGY];
    }

    public void tick(ServerLevel world) {
        tickElectrical(world);
    }

    @Override
    public ElectricalElement getElement() {
        return element;
    }

    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos back = worldPosition.relative(readFacing().getOpposite());
        return new BlockPos[]{back, back};
    }

    private Direction readFacing() {
        return BlockEntityFacing.readOrNorth(this, HandCrankGeneratorBlock.FACING);
    }

    @Override
    public double[] getStateArray() {
        return CrankElement.snapshotState(stateArray);
    }

    @Override
    public void setStateArray(double[] state) {
        CrankElement.assignState(stateArray, state);
    }

    @Override
    public DeviceFault fault(double volts, double frequencyHz) {
        return isActiveSource() ? DeviceFault.NONE : DeviceFault.NOT_RUNNING;
    }

    @Override
    public BlockPos getBlockPos() {
        return this.worldPosition;
    }

    @Override
    public boolean isActiveSource() {
        return CrankElement.isActiveSource(stateArray[CrankElement.STATE_SPEED]);
    }

    @Override
    public boolean isACSource() {
        return false;
    }

    @Override
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
    }

    public void writeStateData(CompoundTag view) {
        CrankElement.writeNbt(view, stateArray[CrankElement.STATE_SPEED], stateArray[CrankElement.STATE_ENERGY]);
    }

    public void readStateData(CompoundTag view) {
        CrankElement.assignState(stateArray, CrankElement.readNbtState(view));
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

    @Override
    public Motion motion() {
        return motion;
    }

    @Override
    public boolean triggerEvent(int id, int parameter) {
        if (id != Motion.STROKE) {
            return super.triggerEvent(id, parameter);
        }
        if (level != null && level.isClientSide()) {
            motion.stroke(level.getGameTime(), CrankElement.CRANK_STROKE);
        }
        return true;
    }
}
