package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.Voltcraft;
import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Tells a player's game which wire end it is leading, so that it can show where the next piece goes. */
public record WireLeadPayload(Optional<WireLeading.Lead> lead) implements CustomPacketPayload {
    public static final Type<WireLeadPayload> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(Voltcraft.MOD_ID, "wire_lead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WireLeadPayload> CODEC =
        ByteBufCodecs.optional(WireLeading.Lead.STREAM_CODEC).map(WireLeadPayload::new, WireLeadPayload::lead).cast();

    @Override
    public Type<WireLeadPayload> type() {
        return ID;
    }
}
