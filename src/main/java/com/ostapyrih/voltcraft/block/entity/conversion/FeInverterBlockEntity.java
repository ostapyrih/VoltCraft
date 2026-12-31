package com.ostapyrih.voltcraft.block.entity.conversion;

import com.ostapyrih.voltcraft.api.device.ElectricalBlockEntity;
import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.device.OutputSpec;
import com.ostapyrih.voltcraft.api.device.RelativeSide;
import com.ostapyrih.voltcraft.block.DeviceBlock;
import com.ostapyrih.voltcraft.block.DeviceOutlines;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.block.wiring.OutletBank;
import com.ostapyrih.voltcraft.device.DeviceAdapter;
import com.ostapyrih.voltcraft.simulation.conversion.EuConverterLogic;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/** Makes 230 V AC of the FE that machines and cables of other mods put in, at the rate of the bridge to FE. */
public class FeInverterBlockEntity extends ElectricalBlockEntity implements OutletHost {
    public static final double VOLTS = 230.0;
    public static final double RATED_WATTS = 3000.0;
    public static final double EFFICIENCY = 0.95;
    public static final double IDLE_WATTS = 5.0;
    public static final double MAX_FE_PER_TICK = feFor(RATED_WATTS);
    public static final int CAPACITY = 2500;
    private static final int MAX_RECEIVE = 128;
    /** Off below this, so that every tick of output can be paid for. */
    private static final int STOP_BELOW = 40;
    /** On again from this, so that a weak supply does not make it flicker every tick. */
    private static final int START_FROM = 250;

    private final OutletBank outlets = new OutletBank(this, 2);
    private int stored;
    /** Part of a FE that is used up but not yet taken from the buffer. */
    private double due;
    private boolean on;
    private double fePerTick;
    private double lossWatts;

    private final IEnergyStorage input = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int offered, boolean simulate) {
            int taken = Math.max(0, Math.min(Math.min(offered, MAX_RECEIVE), CAPACITY - stored));
            if (!simulate && taken > 0) {
                stored += taken;
                setChanged();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int wanted, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public FeInverterBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.FE_INVERTER, pos, state);
    }

    private static double feFor(double outputWatts) {
        return (outputWatts / EFFICIENCY + IDLE_WATTS) / EuConverterLogic.WATTS_PER_EU_TICK;
    }

    @Override
    protected void describe(ElectricalDevice.Builder device) {
        device.output(OutputSpec.ac(() -> on ? VOLTS : 0.0, () -> RATED_WATTS / VOLTS).internalResistance(0.15)
            .terminals(RelativeSide.BACK, RelativeSide.BACK));
    }

    @Override
    protected void electricalTick() {
        double watts = Math.max(0.0, getElectricalDevice().output().reading().watts());
        fePerTick = on || watts > 0.0 ? feFor(watts) : 0.0;
        lossWatts = fePerTick * EuConverterLogic.WATTS_PER_EU_TICK - watts;
        due += fePerTick;
        int paid = Math.min(stored, (int) due);
        if (paid > 0) {
            due -= paid;
            stored -= paid;
            setChanged();
        }
        on = stored >= (on ? STOP_BELOW : START_FROM);
    }

    /** FE goes in at every side but the one with the screws and the one with the sockets. */
    @Nullable
    public IEnergyStorage energyInput(@Nullable Direction side) {
        return side != null && side.getAxis() == outletSide().getAxis() ? null : input;
    }

    public int stored() {
        return stored;
    }

    public boolean isOn() {
        return on;
    }

    public double fePerTick() {
        return fePerTick;
    }

    public double lossWatts() {
        return lossWatts;
    }

    public String describeState() {
        return String.format(Locale.ROOT, "%s | %.0f W / %.0f W | %.1f FE/t | %d / %d FE",
            on ? "ON" : "OFF, needs " + START_FROM + " FE to start", getElectricalDevice().output().reading().watts(), RATED_WATTS,
            fePerTick, stored, CAPACITY);
    }

    @Override
    public OutletBank outletBank() {
        return outlets;
    }

    @Override
    public Direction outletSide() {
        return getBlockState().getValue(DeviceBlock.FACING);
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return DeviceAdapter.modelPoint(outletSide(),
            DeviceOutlines.socketAcross(outlet, outlets.size()), DeviceOutlines.SOCKET_HEIGHT, DeviceOutlines.BRIDGE_FRONT);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        outlets.save(tag);
        tag.putInt("stored", stored);
        tag.putBoolean("on", on);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        outlets.load(tag);
        stored = Math.max(0, Math.min(CAPACITY, tag.getInt("stored")));
        on = tag.getBoolean("on");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
