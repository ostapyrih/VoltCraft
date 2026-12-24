package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S Network payload sent by ConverterScreen when the player adjusts target output voltage.
 */
public record SetConverterVoltagePayload(BlockPos pos, double targetVoltage) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SetConverterVoltagePayload> ID =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "set_converter_voltage"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetConverterVoltagePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetConverterVoltagePayload::pos,
        ByteBufCodecs.DOUBLE, SetConverterVoltagePayload::targetVoltage,
        SetConverterVoltagePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
