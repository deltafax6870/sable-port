package dev.ryanhcode.sable.network.tcp;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Payload sinks backed by the native NeoForge transport. */
public final class SablePacketSender {
    private SablePacketSender() {}

    @FunctionalInterface
    public interface PacketSink {
        void sendPacket(CustomPacketPayload... payloads);
    }

    public static PacketSink player(ServerPlayer player) {
        return payloads -> {
            for (CustomPacketPayload payload : payloads) PacketDistributor.sendToPlayer(player, payload);
        };
    }

    public static PacketSink server() {
        return payloads -> {
            for (CustomPacketPayload payload : payloads) net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(payload);
        };
    }
}
