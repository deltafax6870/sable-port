package dev.ryanhcode.sable.network.tcp;

import dev.ryanhcode.sable.network.packets.tcp.ClientboundDimensionPhysicsPacket;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundFloatingBlockMaterialPacket;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundPhysicsPropertyPacket;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The data synchronization part of Sable's native play protocol. */
public final class SableDataPackets {
    private SableDataPackets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(ClientboundPhysicsPropertyPacket.TYPE, ClientboundPhysicsPropertyPacket.CODEC, ClientboundPhysicsPropertyPacket::handle);
        registrar.playToClient(ClientboundFloatingBlockMaterialPacket.TYPE, ClientboundFloatingBlockMaterialPacket.CODEC, ClientboundFloatingBlockMaterialPacket::handle);
        registrar.playToClient(ClientboundDimensionPhysicsPacket.TYPE, ClientboundDimensionPhysicsPacket.CODEC, ClientboundDimensionPhysicsPacket::handle);
    }
}
