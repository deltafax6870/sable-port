package dev.ryanhcode.sable.mixin.camera.camera_rotation;

import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CompassAngleState.class)
public abstract class CompassItemPropertyFunctionMixin {

    /**
     * @author RyanH
     * @reason Take into account sub-levels
     * <p>
     * The upstream overwrite targeted {@code CompassItemPropertyFunction#getAngleFromEntityToPos(Entity, BlockPos)};
     * the compass angle logic now lives in {@code CompassAngleState} and receives the entity
     * through the {@link ItemOwner} interface, so the same math is injected at head and
     * cancels the vanilla calculation.
     */
    @Inject(method = "getAngleFromEntityToPos", at = @At("HEAD"), cancellable = true)
    private static void sable$getAngleFromEntityToPos(final ItemOwner owner, final BlockPos pos, final CallbackInfoReturnable<Double> cir) {
        Vec3 localPos = Vec3.atCenterOf(pos);
        double entityX = owner.position().x;
        double entityZ = owner.position().z;

        final ActiveSableCompanion helper = Sable.HELPER;
        SubLevel subLevel = null;
        final LivingEntity ownerEntity = owner.asLivingEntity();

        if (ownerEntity != null) {
            subLevel = helper.getContaining(ownerEntity);

            if (subLevel == null) {
                final Entity vehicle = ownerEntity.getVehicle();

                if (vehicle != null) {
                    subLevel = helper.getContaining(vehicle);

                    if (subLevel != null) {
                        final Vec3 localEntityPos = subLevel.lastPose().transformPositionInverse(ownerEntity.position());
                        entityX = localEntityPos.x;
                        entityZ = localEntityPos.z;
                    }
                }
            }
        }

        if (subLevel != null) {
            localPos = subLevel.lastPose().transformPositionInverse(localPos);
        }

        cir.setReturnValue(Math.atan2(localPos.z() - entityZ, localPos.x() - entityX) / (float) (Math.PI * 2));
    }

}
