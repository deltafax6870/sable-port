package dev.ryanhcode.sable.mixin.conduit;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.renderer.blockentity.ConduitRenderer;
import net.minecraft.client.renderer.blockentity.state.ConduitRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConduitRenderer.class)
public class ConduitRendererMixin {
    @Unique private final java.util.Map<ConduitRenderState, Quaternionf> sable$orientations = new java.util.WeakHashMap<>();
    @Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/ConduitBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/ConduitRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
    private void sable$extractOrientation(ConduitBlockEntity entity, ConduitRenderState state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfo ci) {
        var sublevel = Sable.HELPER.getContaining(entity);
        if (sublevel instanceof ClientSubLevel client)
            sable$orientations.put(state, new Quaternionf(client.renderPose(partialTick).orientation()).invert());
        else sable$orientations.remove(state);
    }
    @Inject(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V", ordinal = 5))
    private void sable$reorientEye(ConduitRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        var orientation = sable$orientations.get(state);
        if (orientation != null) pose.mulPose(orientation);
    }
}
