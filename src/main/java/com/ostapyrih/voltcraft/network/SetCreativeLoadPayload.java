package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S Network payload for direct setpoint entry on Creative Load.
 */
public record SetCreativeLoadPayload(BlockPos pos, double targetValue) implements CustomPacketPayload {

    public static final Type<SetCreativeLoadPayload> ID =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "set_creative_load"));

    public static final StreamCodec<ByteBuf, SetCreativeLoadPayload> CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetCreativeLoadPayload::pos,
            ByteBufCodecs.DOUBLE, SetCreativeLoadPayload::targetValue,
            SetCreativeLoadPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
