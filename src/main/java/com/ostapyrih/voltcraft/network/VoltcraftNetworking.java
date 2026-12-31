package com.ostapyrih.voltcraft.network;

import com.ostapyrih.voltcraft.block.wiring.WireLeading;
import com.ostapyrih.voltcraft.item.tool.ThermalImage;
import com.ostapyrih.voltcraft.block.entity.conversion.AbstractPowerConverterBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeGeneratorBlockEntity;
import com.ostapyrih.voltcraft.block.entity.creative.CreativeLoadBlockEntity;
import com.ostapyrih.voltcraft.screen.handler.BlockBoundScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.ConverterScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.CreativeGeneratorScreenHandler;
import com.ostapyrih.voltcraft.screen.handler.CreativeLoadScreenHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.function.BiConsumer;

/**
 * Registers VoltCraft's client-to-server payloads and their server-side handlers.
 *
 * <p>Every handler runs on the server thread and only acts when the player currently has
 * the matching screen open for the targeted block, so a client cannot reconfigure a block
 * it is not looking at.
 */
public final class VoltcraftNetworking {

    private VoltcraftNetworking() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(ThermalImagePayload.ID, ThermalImagePayload.CODEC, (payload, context) -> ThermalImage.show(payload.image()));
        registrar.playToClient(WireLeadPayload.ID, WireLeadPayload.CODEC,
            (payload, context) -> WireLeading.show(context.player(), payload.lead().orElse(null)));
        registerC2S(registrar, SetConverterVoltagePayload.ID, SetConverterVoltagePayload.CODEC, (payload, player) ->
            onScreenAction(player, payload.pos(), ConverterScreenHandler.class, AbstractPowerConverterBlockEntity.class,
                (handler, converter) -> {
                    if (converter.isOutputConfigurable()) {
                        double v = clampToTenth(payload.targetVoltage(), 1.0, 600.0);
                        converter.setTargetOutputVoltage(v);
                        handler.setTargetVoltageLocal(v);
                    }
                }));

        registerC2S(registrar, SetConverterInputVoltagePayload.ID, SetConverterInputVoltagePayload.CODEC, (payload, player) ->
            onScreenAction(player, payload.pos(), ConverterScreenHandler.class, AbstractPowerConverterBlockEntity.class,
                (handler, converter) -> {
                    converter.setNominalInputVoltage(payload.nominalInputVoltage());
                    handler.setNominalInputVoltageLocal(payload.nominalInputVoltage());
                }));

        registerC2S(registrar, ResetConverterTripPayload.ID, ResetConverterTripPayload.CODEC, (payload, player) ->
            onScreenAction(player, payload.pos(), ConverterScreenHandler.class, AbstractPowerConverterBlockEntity.class,
                (handler, converter) -> converter.resetTrip()));

        registerC2S(registrar, SetCreativeGeneratorPayload.ID, SetCreativeGeneratorPayload.CODEC, (payload, player) ->
            onScreenAction(player, payload.pos(), CreativeGeneratorScreenHandler.class, CreativeGeneratorBlockEntity.class,
                (handler, generator) -> generator.setVoltage(clampToTenth(payload.voltage(), 0.0, 10000.0))));

        registerC2S(registrar, SetCreativeLoadPayload.ID, SetCreativeLoadPayload.CODEC, (payload, player) ->
            onScreenAction(player, payload.pos(), CreativeLoadScreenHandler.class, CreativeLoadBlockEntity.class,
                (handler, load) -> load.setTargetValue(clampToTenth(payload.targetValue(), 0.1, 100000.0))));
    }

    /** Registers the payload type and a receiver that runs {@code handler} on the server thread. */
    private static <P extends CustomPacketPayload> void registerC2S(
        PayloadRegistrar registrar,
        CustomPacketPayload.Type<P> id,
        StreamCodec<? super RegistryFriendlyByteBuf, P> codec,
        BiConsumer<P, ServerPlayer> handler
    ) {
        // Handlers run on the main thread by default.
        registrar.playToServer(id, codec, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                handler.accept(payload, player);
            }
        });
    }

    /**
     * Runs {@code action} only if the player has a {@code handlerType} screen open for
     * {@code pos} and the block entity there is a {@code entityType}.
     */
    private static <H extends BlockBoundScreenHandler, E> void onScreenAction(
        ServerPlayer player,
        BlockPos pos,
        Class<H> handlerType,
        Class<E> entityType,
        BiConsumer<H, E> action
    ) {
        if (handlerType.isInstance(player.containerMenu)) {
            H handler = handlerType.cast(player.containerMenu);
            if (handler.getPos().equals(pos)) {
                BlockEntity blockEntity = player.level().getBlockEntity(pos);
                if (entityType.isInstance(blockEntity)) {
                    action.accept(handler, entityType.cast(blockEntity));
                }
            }
        }
    }

    /** Rounds to one decimal place, then clamps into {@code [min, max]}. */
    private static double clampToTenth(double value, double min, double max) {
        return Math.max(min, Math.min(max, Math.round(value * 10.0) / 10.0));
    }
}
