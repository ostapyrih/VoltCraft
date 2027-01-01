package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.electrical.DeviceFault;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.component.VoltcraftDataComponents;
import com.ostapyrih.voltcraft.simulation.core.ElectricalElement;
import com.ostapyrih.voltcraft.simulation.grid.ElectricalTickDedupe;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.TerminalRole;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Counts what goes from the supply to the house. Energy fed back is not counted, and nothing takes the total back. */
public class EnergyMeterBlockEntity extends FixtureBlockEntity implements KernelAttachedBlock, Metering {
    private static final int SYNC_TICKS = 20;
    private static final String KEY_TOTAL = "wattHours";
    private static final double[] NO_STATE = {};

    private final MeteringElement meter = new MeteringElement();
    /** What the clients were last told. */
    private double shownWattHours;

    public EnergyMeterBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.ENERGY_METER, pos, state);
    }

    public double wattHours() {
        return meter.wattHours();
    }

    /** Active power to the house, negative while it feeds the supply. */
    public double watts() {
        return meter.watts();
    }

    public double volts() {
        return meter.volts();
    }

    public double amps() {
        return meter.amps();
    }

    @Override
    public ElectricalElement getElement() {
        return meter;
    }

    /** The live goes through; the neutral is only touched, which makes a port that begins and ends in one place. */
    @Override
    public BlockPos[] getTerminalPositions() {
        BlockPos neutral = WireNodes.host(worldPosition, EnergyMeterBlock.NEUTRAL);
        return new BlockPos[]{WireNodes.host(worldPosition, EnergyMeterBlock.SUPPLY),
            WireNodes.host(worldPosition, EnergyMeterBlock.HOUSE), neutral, neutral};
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
    public void tickElectrical(ServerLevel world) {
        if (!ElectricalTickDedupe.claim(this, world)) {
            return;
        }
        meter.count();
        double wattHours = meter.wattHours();
        if (wattHours != shownWattHours && (world.getGameTime() + worldPosition.hashCode()) % SYNC_TICKS == 0) {
            shownWattHours = wattHours;
            setChanged();
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).putAttachedBlock(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble(KEY_TOTAL, meter.wattHours());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        meter.setWattHours(tag.getDouble(KEY_TOTAL));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The dial keeps its number when the meter is taken off the wall. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (meter.wattHours() > 0.0) {
            components.set(VoltcraftDataComponents.METERED_WATT_HOURS, meter.wattHours());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        meter.setWattHours(input.getOrDefault(VoltcraftDataComponents.METERED_WATT_HOURS, 0.0));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(KEY_TOTAL);
    }
}
