package portchecks.storage;

import dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels.InterpolationHandlerAccessor;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import io.netty.buffer.Unpooled;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

/** Exercises actual native packet codecs after the production mixins have transformed their classes. */
final class EntityPacketRuntimeChecks {
    private static <T> T roundTrip(T packet, StreamCodec<FriendlyByteBuf, T> codec, boolean inPlot, BiConsumer<Boolean, String> check) {
        check.accept(packet instanceof PacketActuallyInSubLevelExtension, "Native movement packet did not acquire the production plot flag");
        ((PacketActuallyInSubLevelExtension) packet).sable$setActuallyInSubLevel(inPlot);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buffer, packet);
            buffer.writeInt(0x5341424c);
            T decoded = codec.decode(buffer);
            check.accept(((PacketActuallyInSubLevelExtension) decoded).sable$isActuallyInSubLevel() == inPlot,
                    "Movement coordinate-space flag must survive the native codec");
            check.accept(buffer.readInt() == 0x5341424c && !buffer.isReadable(), "Movement decoder must preserve packet framing");
            return decoded;
        } finally { buffer.release(); }
    }

    static void run(ServerLevel level, BiConsumer<Boolean, String> check) {
        var state = new PositionMoveRotation(new Vec3(-123456789.25, -64.5, 200000000.75), new Vec3(0.25, -0.5, 1.5), 175.0F, -31.5F);
        var relatives = Set.of(Relative.X, Relative.DELTA_Y, Relative.ROTATE_DELTA);
        for (boolean inPlot : new boolean[]{false, true}) {
            var teleport = new ClientboundTeleportEntityPacket(42, state, relatives, true);
            var decodedTeleport = roundTrip(teleport, ClientboundTeleportEntityPacket.STREAM_CODEC, inPlot, check);
            check.accept(decodedTeleport.equals(teleport), "Teleport record position, velocity, rotation and relative flags must be retained");
            var sync = new ClientboundEntityPositionSyncPacket(43, state, false);
            var decodedSync = roundTrip(sync, ClientboundEntityPositionSyncPacket.STREAM_CODEC, inPlot, check);
            check.accept(decodedSync.equals(sync), "Absolute position-sync record fields must be retained");
            var position = new ClientboundMoveEntityPacket.Pos(44, Short.MIN_VALUE, (short) 0, Short.MAX_VALUE, true);
            var decodedPosition = roundTrip(position, ClientboundMoveEntityPacket.Pos.STREAM_CODEC, inPlot, check);
            check.accept(decodedPosition.getXa() == Short.MIN_VALUE && decodedPosition.getZa() == Short.MAX_VALUE && decodedPosition.isOnGround(),
                    "Relative position packet fields must be retained");
            var rotation = new ClientboundMoveEntityPacket.PosRot(45, (short) -17, (short) 8, (short) 39, (byte) 127, (byte) -64, false);
            var decodedRotation = roundTrip(rotation, ClientboundMoveEntityPacket.PosRot.STREAM_CODEC, inPlot, check);
            check.accept(decodedRotation.getXa() == -17 && decodedRotation.getYRot() == rotation.getYRot() && decodedRotation.getXRot() == rotation.getXRot(),
                    "Relative position/rotation packet fields must be retained");
        }
        var stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        var interpolation = stand.getInterpolation();
        interpolation.setInterpolationLength(7);
        check.accept(((InterpolationHandlerAccessor) interpolation).sable$getInterpolationSteps() == 7,
                "Plot interpolation must read the actual native interpolation length");
        stand.snapTo(Vec3.ZERO, 0, 0);
        interpolation.interpolateTo(new Vec3(7, 0, 0), 90, 45);
        check.accept(interpolation.hasActiveInterpolation() && interpolation.yRot() == 90 && interpolation.xRot() == 45,
                "Native interpolation targets must remain available before plot rotation takes over");
        interpolation.cancel();
        check.accept(!interpolation.hasActiveInterpolation() && stand.position().equals(Vec3.ZERO),
                "Canceling native interpolation must not move the entity before plot interpolation runs");
    }
}
