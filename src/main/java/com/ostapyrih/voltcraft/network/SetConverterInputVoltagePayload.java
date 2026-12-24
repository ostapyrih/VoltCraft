package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S Network payload sent by ConverterScreen when the player selects nominal DC input voltage for inverters.
 */
public record SetConverterInputVoltagePayload(BlockPos pos, double nominalInputVoltage) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SetConverterInputVoltagePayload> ID =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "set_converter_input_voltage"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetConverterInputVoltagePayload> CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetConverterInputVoltagePayload::pos,
        ByteBufCodecs.DOUBLE, SetConverterInputVoltagePayload::nominalInputVoltage,
        SetConverterInputVoltagePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
