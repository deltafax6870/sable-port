package dev.ryanhcode.sable.mixin.entity.entity_leashing;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the native spring/torque calculation and converts its actual inputs and forces between spaces. */
@Mixin(Leashable.class)
public interface LeashableMixin {
    @Inject(method = "leashDistanceTo", at = @At("HEAD"), cancellable = true)
    private void sable$leashDistance(Entity holder, CallbackInfoReturnable<Double> cir) {
        var entity = (Entity)(Object)this;
        var a = Sable.HELPER.projectOutOfSubLevel(entity.level(), entity.getBoundingBox().getCenter());
        var b = Sable.HELPER.projectOutOfSubLevel(holder.level(), holder.getBoundingBox().getCenter());
        cir.setReturnValue(a.distanceTo(b));
    }
    @WrapOperation(method = "computeElasticInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;position()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 sable$leashPosition(Entity entity, Operation<Vec3> original) {
        return Sable.HELPER.projectOutOfSubLevel(entity.level(), original.call(entity));
    }
    @WrapOperation(method = "computeElasticInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private static Vec3 sable$entityAttachment(Vec3 pos, Vec3 offset, Operation<Vec3> original,
            @Local(argsOnly = true, ordinal = 0) Entity entity) {
        var sublevel = Sable.HELPER.getContaining(entity);
        return original.call(pos, sublevel == null ? offset : sublevel.logicalPose().transformNormal(offset));
    }
    @WrapOperation(method = "computeElasticInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", ordinal = 1))
    private static Vec3 sable$holderAttachment(Vec3 pos, Vec3 offset, Operation<Vec3> original,
            @Local(argsOnly = true, ordinal = 1) Entity entity) {
        var sublevel = Sable.HELPER.getContaining(entity);
        return original.call(pos, sublevel == null ? offset : sublevel.logicalPose().transformNormal(offset));
    }
    @WrapOperation(method = "checkElasticInteractions", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$localLeashForce(Entity entity, Vec3 force, Operation<Void> original) {
        var sublevel = Sable.HELPER.getContaining(entity);
        original.call(entity, sublevel == null ? force : sublevel.logicalPose().transformNormalInverse(force));
    }
}
