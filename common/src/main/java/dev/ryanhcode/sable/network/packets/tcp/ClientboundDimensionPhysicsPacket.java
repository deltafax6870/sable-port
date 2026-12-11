package dev.ryanhcode.sable.network.packets.tcp;

import dev.ryanhcode.sable.port.SableIds;
import dev.ryanhcode.sable.network.tcp.SableTCPPacket;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysics;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public record ClientboundDimensionPhysicsPacket(List<DimensionPhysics> dimensionPhysics) implements SableTCPPacket {
    public static final CustomPacketPayload.Type<ClientboundDimensionPhysicsPacket> TYPE = new CustomPacketPayload.Type<>(SableIds.path("dimension_physics"));

    public static final StreamCodec<ByteBuf, ClientboundDimensionPhysicsPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(
                    ArrayList::new,
                    DimensionPhysics.STREAM_CODEC
            ), ClientboundDimensionPhysicsPacket::dimensionPhysics,
            ClientboundDimensionPhysicsPacket::new
    );


    @Override
    public void handle(final IPayloadContext context) {
        context.enqueueWork(() -> {
            DimensionPhysicsData.clearPhysics();
            for (final DimensionPhysics dimensionPhysic : this.dimensionPhysics) {
                final ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimensionPhysic.dimension());
                DimensionPhysicsData.putPhysics(dimension, dimensionPhysic);
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
