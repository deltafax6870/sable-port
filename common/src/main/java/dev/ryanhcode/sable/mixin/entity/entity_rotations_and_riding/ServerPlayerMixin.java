package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin extends Player {

    @Shadow public ServerGamePacketListenerImpl connection;

    public ServerPlayerMixin(final Level level, final GameProfile gameProfile) {
        super(level, gameProfile);
    }

    @WrapOperation(method = "startRiding", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V"))
    private void sable$adjustTeleportPacket(final ServerGamePacketListenerImpl instance, final PositionMoveRotation destination,
            final Set<Relative> relatives, final Operation<Void> original) {
        final Entity vehicle = this.getVehicle();
        final SubLevel containingSubLevel = vehicle == null ? null : Sable.HELPER.getContaining(vehicle);
        if (containingSubLevel == null) {
            original.call(instance, destination, relatives);
            return;
        }

        this.teleportSetPosition(destination, relatives);
        final Vec3 position = containingSubLevel.logicalPose().transformPositionInverse(this.position());
        final Vec3 movement = containingSubLevel.logicalPose().transformNormalInverse(this.getDeltaMovement());
        this.connection.send(new ClientboundPlayerPositionPacket(-1,
                new PositionMoveRotation(position, movement, this.getYRot(), this.getXRot()), Set.of()));
    }
}
