package com.ostapyrih.voltcraft.block.wiring;


import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.grid.GridDevices;
import com.ostapyrih.voltcraft.simulation.grid.GridManager;
import com.ostapyrih.voltcraft.simulation.grid.KernelAttachedBlock;
import com.ostapyrih.voltcraft.simulation.grid.WireNodes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Knows which device is plugged into which outlet, so the devices of other mods need to store nothing. */
public class OutletBlockEntity extends FixtureBlockEntity {
    /** Blocks between a socket and a device with a cord of its own. */
    public static final int DEVICE_CORD = 3;

    private final BlockPos[] plugs;

    public OutletBlockEntity(BlockPos pos, BlockState state) {
        super(VoltcraftBlockEntityTypes.OUTLET, pos, state);
        this.plugs = new BlockPos[outletBlock().outlets()];
    }

    public final OutletBlock outletBlock() {
        return (OutletBlock) getBlockState().getBlock();
    }

    /** Position of the device plugged in, or null. */
    @Nullable
    public BlockPos plug(int outlet) {
        return plugs[outlet];
    }

    void setPlug(int outlet, @Nullable BlockPos device) {
        plugs[outlet] = device == null ? null : device.immutable();
        setChanged();
        if (level instanceof ServerLevel world) {
            GridManager.get(world).markTopologyDirty();
            world.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether the block at {@code pos} has a plug. */
    public static boolean hasPlug(BlockGetter level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof OutletBlock outlet) {
            return outlet.isLead();
        }
        KernelAttachedBlock device = GridDevices.of(level.getBlockEntity(pos));
        return device != null && device.hasPlug();
    }

    private static int cordLength(BlockGetter level, BlockPos device) {
        return level.getBlockState(device).getBlock() instanceof OutletBlock lead && lead.isLead() ? lead.leadLength() : DEVICE_CORD;
    }

    /** Whether the cord of the device at {@code device} is long enough. */
    boolean isInReach(BlockPos device) {
        double reach = cordLength(level, device) + 0.5;
        return worldPosition.distSqr(device) <= reach * reach;
    }

    @Override
    public List<Cord> cords() {
        List<Cord> out = new ArrayList<>();
        for (int i = 0; i < plugs.length; i++) {
            if (plugs[i] != null && level != null) {
                out.add(new Cord(i, plugs[i], cordLength(level, plugs[i])));
            }
        }
        return out;
    }

    @Override
    public void checkCords(ServerLevel world) {
        for (int i = 0; i < plugs.length; i++) {
            if (plugs[i] != null && world.isLoaded(plugs[i]) && !hasPlug(world, plugs[i])) {
                setPlug(i, null);
            }
        }
    }

    /** An overloaded cord burns through and takes the extension lead with it. */
    @Override
    public void burn(ServerLevel world, int slot) {
        int outlet = slot - WireNodes.CORD_SLOT;
        if (outlet < 0 || outlet >= plugs.length || plugs[outlet] == null) {
            return;
        }
        BlockPos device = plugs[outlet];
        setPlug(outlet, null);
        WireLaying.smoke(world, worldPosition);
        if (world.isLoaded(device) && world.getBlockState(device).getBlock() instanceof OutletBlock) {
            WireLaying.smoke(world, device);
            world.destroyBlock(device, false);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int i = 0; i < plugs.length; i++) {
            if (plugs[i] != null) {
                tag.put("plug" + i, NbtUtils.writeBlockPos(plugs[i]));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int i = 0; i < plugs.length; i++) {
            plugs[i] = NbtUtils.readBlockPos(tag, "plug" + i).orElse(null);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        // An empty tag means every plug is out; the default handler would skip it.
        loadWithComponents(packet.getTag(), registries);
    }
}
