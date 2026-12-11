package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.EntityStickExtension;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.packet_mixin.PacketActuallyInSubLevelExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Shadow private ClientLevel level;

    @Unique
    private static boolean sable$actuallyInPlot(final Object packet) {
        return packet instanceof PacketActuallyInSubLevelExtension flag && flag.sable$isActuallyInSubLevel();
    }

    @WrapOperation(method = "handleEntityPositionSync", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/phys/Vec3;FF)V"))
    private void sable$syncPosition(final Entity entity, final Vec3 position, final float yaw, final float pitch,
            final Operation<Void> original, @Local(argsOnly = true) final ClientboundEntityPositionSyncPacket packet) {
        this.sable$update(entity, position, yaw, pitch, false, sable$actuallyInPlot(packet));
    }

    @WrapOperation(method = "handleEntityPositionSync", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;snapTo(Lnet/minecraft/world/phys/Vec3;FF)V"))
    private void sable$snapPosition(final Entity entity, final Vec3 position, final float yaw, final float pitch,
            final Operation<Void> original, @Local(argsOnly = true) final ClientboundEntityPositionSyncPacket packet) {
        this.sable$update(entity, position, yaw, pitch, true, sable$actuallyInPlot(packet));
    }

    @WrapOperation(method = "handleMoveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/phys/Vec3;FF)V"))
    private void sable$moveAndRotate(final Entity entity, final Vec3 position, final float yaw, final float pitch,
            final Operation<Void> original, @Local(argsOnly = true) final ClientboundMoveEntityPacket packet) {
        this.sable$update(entity, position, yaw, pitch, false, sable$actuallyInPlot(packet));
    }

    @WrapOperation(method = "handleMoveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveOrInterpolateTo(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$move(final Entity entity, final Vec3 position, final Operation<Void> original,
            @Local(argsOnly = true) final ClientboundMoveEntityPacket packet) {
        final var interpolation = entity.getInterpolation();
        this.sable$update(entity, position, interpolation == null ? entity.getYRot() : interpolation.yRot(),
                interpolation == null ? entity.getXRot() : interpolation.xRot(), false, sable$actuallyInPlot(packet));
    }

    @WrapOperation(method = "handleTeleportEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z"))
    private boolean sable$teleport(final PositionMoveRotation change, final Set<Relative> relatives,
            final Entity entity, final boolean interpolate, final Operation<Boolean> original,
            @Local(argsOnly = true) final ClientboundTeleportEntityPacket packet) {
        final var container = SubLevelContainer.getContainer(this.level);
        if (container == null) return original.call(change, relatives, entity, interpolate);
        final var values = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(entity), change, relatives);
        final var extension = (EntityStickExtension) entity;
        if (extension.sable$getPlotPosition() == null && Sable.HELPER.getContaining(this.level, values.position()) == null
                && Sable.HELPER.getContaining(entity) == null && !container.inBounds(BlockPos.containing(values.position()))) {
            return original.call(change, relatives, entity, interpolate);
        }
        boolean smooth = interpolate && entity.position().distanceToSqr(values.position()) <= 4096.0;
        this.sable$update(entity, values.position(), values.yRot(), values.xRot(), !smooth, sable$actuallyInPlot(packet));
        entity.setDeltaMovement(values.deltaMovement());
        return smooth;
    }

    @Unique
    private void sable$update(final Entity entity, Vec3 position, final float yaw, final float pitch,
            final boolean snap, final boolean actuallyInPlot) {
        final var container = SubLevelContainer.getContainer(this.level);
        if (container == null) {
            sable$nativeMove(entity, position, yaw, pitch, snap);
            return;
        }
        final var extension = (EntityStickExtension) entity;
        final SubLevel subLevel = Sable.HELPER.getContaining(this.level, position);
        final Vec3 plotPosition = extension.sable$getPlotPosition();
        if (!actuallyInPlot && subLevel == null && container.inBounds(BlockPos.containing(position))) return;

        if (subLevel != null && !actuallyInPlot) {
            if (!(entity instanceof LivingEntity)) {
                sable$nativeMove(entity, subLevel.logicalPose().transformPosition(position), yaw, pitch, snap);
                return;
            }
            if (plotPosition == null) {
                extension.sable$setPlotPosition(subLevel.logicalPose().transformPositionInverse(entity.position()));
            } else {
                final SubLevel previous = Sable.HELPER.getContaining(this.level, plotPosition);
                if (previous != null && previous != subLevel) {
                    extension.sable$setPlotPosition(subLevel.logicalPose().transformPositionInverse(previous.logicalPose().transformPosition(plotPosition)));
                }
            }
            if (snap) {
                entity.getInterpolation().cancel();
                entity.setYRot(yaw); entity.setXRot(pitch);
            } else {
                entity.moveOrInterpolateTo(yaw, pitch);
            }
            final int steps = snap ? 0 : ((InterpolationHandlerAccessor) entity.getInterpolation()).sable$getInterpolationSteps();
            extension.sable$plotLerpTo(position, steps);
        } else {
            final SubLevel previous = Sable.HELPER.getContaining(this.level, entity.position());
            if (subLevel != null && actuallyInPlot && previous != subLevel) {
                entity.setPos(subLevel.logicalPose().transformPositionInverse(entity.position()));
            } else if (previous != null && subLevel == null) {
                entity.setPos(previous.logicalPose().transformPosition(entity.position()));
            }
            sable$nativeMove(entity, position, yaw, pitch, snap);
            extension.sable$setPlotPosition(null);
        }
    }

    @Unique
    private static void sable$nativeMove(Entity entity, Vec3 position, float yaw, float pitch, boolean snap) {
        if (snap) entity.snapTo(position, yaw, pitch);
        else entity.moveOrInterpolateTo(position, yaw, pitch);
    }
}
