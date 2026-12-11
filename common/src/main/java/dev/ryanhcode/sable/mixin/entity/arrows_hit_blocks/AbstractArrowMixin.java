package dev.ryanhcode.sable.mixin.entity.arrows_hit_blocks;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes the delta movement that arrows get & the direction they face when they hit blocks
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin extends Entity {

    @Shadow protected abstract boolean isInGround();

    public AbstractArrowMixin(final EntityType<?> type, final Level level) { super(type, level); }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$embedArrow(AbstractArrow arrow, Vec3 originalPosition,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
            @Local(argsOnly = true) BlockHitResult hit) {
        var sublevel = Sable.HELPER.getContaining(this.level(), hit.getLocation());
        if (sublevel == null) { original.call(arrow, originalPosition); return; }
        var localPosition = sublevel.logicalPose().transformPositionInverse(this.position());
        if (sublevel instanceof ServerSubLevel server && !this.isInGround())
            RigidBodyHandle.of(server).applyImpulseAtPoint(localPosition, sublevel.logicalPose().transformNormalInverse(this.getDeltaMovement()));
        var incoming = sublevel.logicalPose().transformNormalInverse(this.getDeltaMovement());
        var nudge = new Vec3(Math.signum(incoming.x), Math.signum(incoming.y), Math.signum(incoming.z)).scale(0.05F);
        original.call(arrow, localPosition.subtract(nudge));
        this.setXRot((float)(Mth.atan2(incoming.y, incoming.horizontalDistance()) * 180.0 / Math.PI));
        this.setYRot((float)(Mth.atan2(incoming.x, incoming.z) * 180.0 / Math.PI));
        this.xRotO = this.getXRot(); this.yRotO = this.getYRot();
    }

    @Inject(method = "startFalling", at = @At("TAIL"))
    private void sable$startFalling(final CallbackInfo ci) {
        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        
        if (subLevel != null) {
            EntitySubLevelUtil.kickEntity(subLevel, this);
        }
    }

    @Redirect(method = "shouldFall", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean sable$noCollision(final Level level, final AABB aabb) {
        final boolean original = level.noCollision(this, aabb);

        if (!original) return false;

        return CanFallAtleastHelper.canFallAtleastWithSubLevels(level, aabb) == null;
    }
}
