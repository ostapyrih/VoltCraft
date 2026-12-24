package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.item.tool.ThermalImage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to the player who looks through a thermal camera. */
public record ThermalImagePayload(ThermalImage image) implements CustomPacketPayload {
    public static final Type<ThermalImagePayload> ID =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "thermal_image"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ThermalImage.Spot> SPOT = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ThermalImage.Spot::pos, ByteBufCodecs.FLOAT, ThermalImage.Spot::celsius, ThermalImage.Spot::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ThermalImagePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.FLOAT, payload -> payload.image.airC(),
        SPOT.apply(ByteBufCodecs.list()), payload -> payload.image.spots(),
        (air, spots) -> new ThermalImagePayload(new ThermalImage(air, spots)));

    @Override
    public Type<ThermalImagePayload> type() {
        return ID;
    }
}
