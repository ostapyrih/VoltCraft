package com.ostapyrih.voltcraft.api;

import com.ostapyrih.voltcraft.api.device.ElectricalDevice;
import com.ostapyrih.voltcraft.api.spi.VoltcraftProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;

import java.util.ServiceLoader;

/**
 * Entry point for other mods. Everything under {@code com.ostapyrih.voltcraft.api} keeps working
 * within one major {@link #VERSION}; nothing outside it does. See {@code docs/api.md}.
 */
public final class VoltcraftApi {
    public static final String VERSION = "1.5.0";
    /** Length of one tick in seconds. */
    public static final double TICK_SECONDS = 0.05;
    /**
     * One second of play stands for this many of a real device, so an hour of play is a day of use. Anything that stores
     * energy or turns it into goods should count this many times more joules than the clock says.
     */
    public static final double TIME_SCALE = Double.valueOf(24.0); // Boxed, or the compiler would copy the number into other mods.

    /**
     * How VoltCraft finds the device of a block entity that does not implement
     * {@link com.ostapyrih.voltcraft.api.device.ElectricalDeviceHost}. A mod that also works without VoltCraft
     * registers its devices here from a class it loads only when VoltCraft is present.
     */
    public static final BlockCapability<ElectricalDevice, Void> DEVICE = BlockCapability.createVoid(
        ResourceLocation.fromNamespaceAndPath("voltcraft", "electrical_device"), ElectricalDevice.class);

    private VoltcraftApi() {
    }

    /** Starts describing the electrical side of a block entity. Safe in its constructor and on the client. */
    public static ElectricalDevice.Builder device(BlockEntity owner) {
        return provider().device(owner);
    }

    /** Energy in watt-hours of {@code watts} flowing for one tick, at {@link #TIME_SCALE}. */
    public static double wattHoursPerTick(double watts) {
        return watts * TICK_SECONDS * TIME_SCALE / 3600.0;
    }

    /** The implementation inside the mod; not for direct use. */
    public static VoltcraftProvider provider() {
        return Holder.PROVIDER;
    }

    private static final class Holder {
        private static final VoltcraftProvider PROVIDER = ServiceLoader
            .load(VoltcraftProvider.class, VoltcraftApi.class.getClassLoader()).findFirst()
            .orElseThrow(() -> new IllegalStateException("The VoltCraft mod is not installed"));
    }
}
