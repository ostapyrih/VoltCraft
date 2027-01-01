package com.ostapyrih.voltcraft.block.wiring;

import com.ostapyrih.voltcraft.api.device.PlugType;
import com.ostapyrih.voltcraft.block.entity.VoltcraftBlockEntityTypes;
import com.ostapyrih.voltcraft.simulation.wire.OutletHost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A wall socket or an extension lead. */
public class OutletBlockEntity extends FixtureBlockEntity implements OutletHost {
    private final OutletBank bank;

    public OutletBlockEntity(BlockPos pos, BlockState state) {
        this(VoltcraftBlockEntityTypes.OUTLET, pos, state);
    }

    protected OutletBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.bank = new OutletBank(this, outletBlock().outlets(), outletBlock().supply());
    }

    public final OutletBlock outletBlock() {
        return (OutletBlock) getBlockState().getBlock();
    }

    @Override
    public OutletBank outletBank() {
        return bank;
    }

    @Nullable
    public BlockPos plug(int outlet) {
        return bank.plug(outlet);
    }

    @Override
    public PlugType outletType(int outlet) {
        return outletBlock().type();
    }

    /** The ports of a USB socket hang on the output of the supply inside. */
    @Override
    public int outletNode(int outlet, int pin) {
        return outletBlock().supply() != null ? 2 + pin : pin;
    }

    @Override
    public double outletRadius(int outlet) {
        return outletBlock().radius();
    }

    @Override
    public Direction outletSide() {
        return getBlockState().getValue(FixtureBlock.FACING);
    }

    @Override
    public Vec3 outletPosition(int outlet) {
        return new Vec3(0.5, 0.5, 0.5).add(Vec3.atLowerCornerOf(outletSide().getNormal()).scale(outletBlock().front() / 16.0 - 0.5))
            .add(Vec3.atLowerCornerOf(FixtureBlock.right(outletSide()).getNormal()).scale(outletBlock().offset(outlet)))
            .add(Vec3.atLowerCornerOf(FixtureBlock.up(outletSide()).getNormal()).scale(outletBlock().rise() / 16.0));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        bank.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        bank.load(tag);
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
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        // An empty tag means every plug is out; the default handler would skip it.
        loadWithComponents(packet.getTag(), registries);
    }
}
