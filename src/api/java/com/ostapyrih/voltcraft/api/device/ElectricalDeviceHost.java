package com.ostapyrih.voltcraft.api.device;

/**
 * Implemented by a block entity with an {@link ElectricalDevice}. The multimeter, the terminal labels
 * and the cables find the device through it. For an optional dependency use
 * {@link com.ostapyrih.voltcraft.api.VoltcraftApi#DEVICE} instead.
 */
public interface ElectricalDeviceHost {
    /** Always the same object. */
    ElectricalDevice getElectricalDevice();
}
