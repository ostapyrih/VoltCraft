package com.ostapyrih.voltcraft.api.device;

import com.ostapyrih.voltcraft.api.VoltcraftApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity that joins and leaves the grid by itself. The front of the block is its
 * {@code facing} property; a block without one faces north.
 */
public abstract class ElectricalBlockEntity extends BlockEntity implements ElectricalDeviceHost {
    private ElectricalDevice device;

    protected ElectricalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Describes the ports. Called once. */
    protected abstract void describe(ElectricalDevice.Builder device);

    /** Called every server tick with fresh readings. */
    protected void electricalTick() {
    }

    @Override
    public final ElectricalDevice getElectricalDevice() {
        if (device == null) {
            ElectricalDevice.Builder builder = VoltcraftApi.device(this).onTick(this::electricalTick);
            describe(builder);
            device = builder.build();
        }
        return device;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        getElectricalDevice().attach();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        getElectricalDevice().detach();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        getElectricalDevice().load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        getElectricalDevice().save(tag);
    }
}
