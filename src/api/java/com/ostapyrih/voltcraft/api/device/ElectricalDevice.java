package com.ostapyrih.voltcraft.api.device;

import net.minecraft.nbt.CompoundTag;

/**
 * A block entity's place in the electrical grid: one input, one output, or both. Build it once with
 * {@link com.ostapyrih.voltcraft.api.VoltcraftApi#device} and keep it as long as the block entity lives.
 *
 * <p>{@link ElectricalBlockEntity} does everything below by itself.</p>
 */
public interface ElectricalDevice {
    /** @throws IllegalStateException when the device was built without an input */
    ElectricalPort input();

    /** @throws IllegalStateException when the device was built without an output */
    ElectricalPort output();

    /** Joins the grid; call it from {@code BlockEntity.onLoad()}. Does nothing on the client. */
    void attach();

    /** Leaves the grid; call it from {@code BlockEntity.setRemoved()}. */
    void detach();

    /** Remembers a latched port over a restart. */
    void save(CompoundTag tag);

    void load(CompoundTag tag);

    interface Builder {
        Builder input(InputSpec spec);

        Builder output(OutputSpec spec);

        /** Runs once per server tick while the device is in the grid, with fresh readings. */
        Builder onTick(Runnable listener);

        /** @throws IllegalStateException without any port, or when the input and the output share a side */
        ElectricalDevice build();
    }
}
