package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    /**
     * @author RyanH
     * @reason Take into account sub-levels
     * <p>
     * The upstream redirect replaced the name tag's camera orientation inside
     * {@code renderNameTag}; the 26.1.2 renderer submits name tags through
     * {@code submitNameDisplay} and applies the camera orientation inside the
     * name tag feature renderer, so the corrected orientation is applied to the
     * camera state passed to the name tag submit here (and restored afterwards,
     * since the camera state object is shared).
     */
    @Redirect(
        method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitNameTag(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZIDLnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
        )
    )
    private void sable$renderNameTag(
        final SubmitNodeCollector instance,
        final PoseStack poseStack,
        final Vec3 nameTagAttachment,
        final int offset,
        final Component name,
        final boolean seeThrough,
        final int lightCoords,
        final double distanceToCameraSq,
        final CameraRenderState camera,
        @Local(argsOnly = true) final EntityRenderState state
    ) {
        var snapshot = dev.ryanhcode.sable.port.SableEntitySnapshots.get(state);
        if (snapshot == null) {
            instance.submitNameTag(poseStack, nameTagAttachment, offset, name, seeThrough, lightCoords, distanceToCameraSq, camera);
            return;
        }
        poseStack.pushPose();
        try {
            poseStack.translate(nameTagAttachment.x, nameTagAttachment.y, nameTagAttachment.z);
            poseStack.mulPose(new Quaternionf(snapshot.orientation()).conjugate());
            instance.submitNameTag(poseStack, Vec3.ZERO, offset, name, seeThrough, lightCoords, distanceToCameraSq, camera);
        } finally { poseStack.popPose(); }
    }
}
