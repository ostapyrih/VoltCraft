package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-to-Server network packet requesting an immediate manual protection trip reset
 * on a power converter block entity (Inverter, MPPT, DC-DC Converter, etc.).
 */
public record ResetConverterTripPayload(BlockPos pos) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ResetConverterTripPayload> ID =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "reset_converter_trip"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ResetConverterTripPayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ResetConverterTripPayload::pos,
        ResetConverterTripPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
