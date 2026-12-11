package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Retains Sable's coordinate-space flag when a native packet switches to a record codec. */
public final class SableEntityPacketCodecs {
    private SableEntityPacketCodecs() {}

    public static <T> StreamCodec<FriendlyByteBuf, T> withPlotFlag(StreamCodec<FriendlyByteBuf, T> nativeCodec) {
        return StreamCodec.of((buffer, packet) -> {
            nativeCodec.encode(buffer, packet);
            buffer.writeBoolean(((PacketActuallyInSubLevelExtension) packet).sable$isActuallyInSubLevel());
        }, buffer -> {
            T packet = nativeCodec.decode(buffer);
            ((PacketActuallyInSubLevelExtension) packet).sable$setActuallyInSubLevel(buffer.readBoolean());
            return packet;
        });
    }
}
