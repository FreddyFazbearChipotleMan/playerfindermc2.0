package com.example.playerfinder;

import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Runs on both sides. On a server, it answers "where is this player?". */
public class PlayerFinder implements ModInitializer {
    public record Request(UUID id) implements CustomPacketPayload {
        public static final Type<Request> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath("playerfinder", "request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
                StreamCodec.composite(UUIDUtil.STREAM_CODEC, Request::id, Request::new);

        @Override public Type<Request> type() { return TYPE; }
    }

    public record Position(UUID id, double x, double y, double z, String dimension)
            implements CustomPacketPayload {
        public static final Type<Position> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath("playerfinder", "position"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Position> CODEC =
                StreamCodec.composite(
                        UUIDUtil.STREAM_CODEC, Position::id,
                        ByteBufCodecs.DOUBLE, Position::x,
                        ByteBufCodecs.DOUBLE, Position::y,
                        ByteBufCodecs.DOUBLE, Position::z,
                        ByteBufCodecs.STRING_UTF8, Position::dimension,
                        Position::new);

        @Override public Type<Position> type() { return TYPE; }
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Position.TYPE, Position.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (payload, context) -> {
            ServerPlayer target = context.server().getPlayerList().getPlayer(payload.id());
            if (target == null) return;
            ServerPlayNetworking.send(context.player(), new Position(
                    payload.id(), target.getX(), target.getY(), target.getZ(),
                    target.level().dimension().identifier().toString()));
        });
    }
}
