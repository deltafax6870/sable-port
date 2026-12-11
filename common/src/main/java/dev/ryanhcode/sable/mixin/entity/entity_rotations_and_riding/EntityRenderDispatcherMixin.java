package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.port.SableEntitySnapshots;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void sable$submitPosedModel(EntityRenderer renderer, EntityRenderState state, PoseStack pose,
            SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
        var snapshot = SableEntitySnapshots.get(state);
        if (snapshot == null) { original.call(renderer, state, pose, collector, camera); return; }
        pose.pushPose();
        try {
            var pivot = snapshot.pivot(); var offset = snapshot.offset();
            pose.translate(pivot.x() + offset.x(), pivot.y() + offset.y(), pivot.z() + offset.z());
            pose.mulPose(new Quaternionf(snapshot.orientation()));
            pose.translate(-pivot.x(), -pivot.y(), -pivot.z());
            original.call(renderer, state, pose, collector, camera);
        } finally { pose.popPose(); }
    }
}
