package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Networks standing entities in plot coordinates without changing their world position during sync. */
@Mixin(ServerEntity.class)
public class ServerEntityMixin {
    @Shadow @Final
    private Entity entity;

    @Unique
    private Vec3 sable$networkPosition(final Entity entity, final Vec3 position) {
        final SubLevel tracking = Sable.HELPER.getTrackingSubLevel(entity);
        return tracking == null ? position : tracking.lastPose().transformPositionInverse(position);
    }

    @WrapOperation(method = {"<init>", "sendChanges", "handleMinecartPosRot"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;trackingPosition()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 sable$trackingPosition(final Entity entity, final Operation<Vec3> original) {
        return this.sable$networkPosition(entity, original.call(entity));
    }

    @WrapOperation(method = "sendChanges", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/game/ClientboundEntityPositionSyncPacket;of(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/protocol/game/ClientboundEntityPositionSyncPacket;"))
    private ClientboundEntityPositionSyncPacket sable$absolutePosition(final Entity entity,
            final Operation<ClientboundEntityPositionSyncPacket> original) {
        final var packet = original.call(entity);
        final var values = packet.values();
        return new ClientboundEntityPositionSyncPacket(packet.id(),
                new PositionMoveRotation(this.sable$networkPosition(entity, values.position()), values.deltaMovement(), values.yRot(), values.xRot()),
                packet.onGround());
    }

    @WrapOperation(method = "sendChanges", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerEntity$Synchronizer;sendToTrackingPlayers(Lnet/minecraft/network/protocol/Packet;)V"))
    private void sable$markCoordinateSpace(final ServerEntity.Synchronizer synchronizer,
            final Packet<? super ClientGamePacketListener> packet, final Operation<Void> original) {
        if (packet instanceof PacketActuallyInSubLevelExtension extension) {
            extension.sable$setActuallyInSubLevel(Sable.HELPER.getContaining(this.entity) != null);
        }
        original.call(synchronizer, packet);
    }
}
