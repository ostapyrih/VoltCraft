package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S Network payload for direct voltage setpoint entry on Creative Generator.
 */
public record SetCreativeGeneratorPayload(BlockPos pos, double voltage) implements CustomPacketPayload {

    public static final Type<SetCreativeGeneratorPayload> ID =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "set_creative_generator"));

    public static final StreamCodec<ByteBuf, SetCreativeGeneratorPayload> CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetCreativeGeneratorPayload::pos,
            ByteBufCodecs.DOUBLE, SetCreativeGeneratorPayload::voltage,
            SetCreativeGeneratorPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
