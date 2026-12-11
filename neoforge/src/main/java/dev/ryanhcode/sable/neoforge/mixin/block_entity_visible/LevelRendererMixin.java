package dev.ryanhcode.sable.neoforge.mixin.block_entity_visible;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies plot transforms at the native block-entity visibility and distance checks. */
@Mixin(value = BlockEntityRenderDispatcher.class, priority = 2000)
public class LevelRendererMixin {
    @ModifyExpressionValue(method = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;getRenderBoundingBox(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/minecraft/world/phys/AABB;"))
    private AABB sable$worldBounds(final AABB bounds) {
        final var subLevel = Sable.HELPER.getContainingClient(bounds.getCenter());
        if (subLevel == null) return bounds;
        final var transformed = new BoundingBox3d(bounds);
        return transformed.transform(subLevel.renderPose(), transformed).toMojang();
    }

    @WrapOperation(method = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean sable$localCamera(final BlockEntityRenderer<?, ?> renderer, final BlockEntity entity,
            final Vec3 camera, final Operation<Boolean> original) {
        final var subLevel = Sable.HELPER.getContainingClient(entity.getBlockPos().getCenter());
        final Vec3 localCamera = subLevel != null ? subLevel.renderPose().transformPositionInverse(camera) : camera;
        return original.call(renderer, entity, localCamera);
    }
}
