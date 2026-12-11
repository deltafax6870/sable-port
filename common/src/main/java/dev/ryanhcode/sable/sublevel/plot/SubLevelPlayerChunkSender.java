package dev.ryanhcode.sable.sublevel.plot;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LevelLightEngine;

import java.util.function.Consumer;

public class SubLevelPlayerChunkSender {

    /**
     * A version of {@link net.minecraft.server.network.PlayerChunkSender} that uses the plots light engine
     */
    public static void sendChunk(final Consumer<Packet<? super ClientGamePacketListener>> listener, final LevelLightEngine lightEngine, final LevelChunk chunk) {
        // NeoForge returns Packet<?> here; the target API always constructs a clientbound bundle.
        listener.accept((ClientboundBundlePacket) chunk.getAuxLightManager(chunk.getPos()).sendLightDataTo(
                new ClientboundLevelChunkWithLightPacket(chunk, lightEngine, null, null)));
    }

    /**
     * A version of {@link net.minecraft.server.network.PlayerChunkSender} that uses the plots light engine
     */
    public static void sendChunkPoiData(final ServerPlayer player, final ServerLevel level, final LevelChunk chunk) {
        final ChunkPos chunkPos = chunk.getPos();
        level.debugSynchronizers().startTrackingChunk(player, chunkPos);
    }

}
