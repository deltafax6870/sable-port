package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ryanhcode.sable.mixinterface.BlockEntityRenderDispatcherExtension;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin implements BlockEntityRenderDispatcherExtension {
    @Unique private Vec3 sable$cameraPos;

    @ModifyExpressionValue(method = "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;cameraPos:Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 sable$localCamera(Vec3 original) {
        return sable$cameraPos != null ? sable$cameraPos : original;
    }

    @Override
    public void sable$setCameraPosition(@Nullable Vec3 pos) { sable$cameraPos = pos; }
}
