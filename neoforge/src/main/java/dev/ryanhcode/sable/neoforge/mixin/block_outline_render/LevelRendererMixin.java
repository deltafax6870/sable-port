package dev.ryanhcode.sable.neoforge.mixin.block_outline_render;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the extracted structure pose to native outlines and custom NeoForge outline renderers. */
@Mixin(value = LevelRenderer.class, priority = 2000)
public abstract class LevelRendererMixin {
    @Shadow private ClientLevel level;
    @Unique private BlockOutlineRenderState sable$outline;
    @Unique private Vec3 sable$position;
    @Unique private Quaternionf sable$rotation;
    @Inject(method = "extractBlockOutline", at = @At("TAIL"))
    private void sable$extractOutline(Camera camera, LevelRenderState state, CallbackInfo ci) {
        sable$outline = null;
        var outline = state.blockOutlineRenderState;
        if (outline == null) return;
        if (Sable.HELPER.getContaining(level, outline.pos()) instanceof ClientSubLevel client) {
            var pose = client.renderPose();
            sable$outline = outline;
            sable$position = pose.transformPosition(Vec3.atLowerCornerOf(outline.pos()));
            sable$rotation = new Quaternionf(pose.orientation());
        }
    }
    @WrapMethod(method = "renderBlockOutline")
    private void sable$renderOutline(MultiBufferSource.BufferSource buffers, PoseStack pose, boolean translucent,
            LevelRenderState state, Operation<Void> original) {
        if (sable$outline == null || state.blockOutlineRenderState != sable$outline) {
            original.call(buffers, pose, translucent, state); return;
        }
        var camera = state.cameraRenderState.pos;
        var block = sable$outline.pos();
        pose.pushPose();
        try {
            pose.translate(sable$position.x - camera.x, sable$position.y - camera.y, sable$position.z - camera.z);
            pose.mulPose(sable$rotation);
            pose.translate(camera.x - block.getX(), camera.y - block.getY(), camera.z - block.getZ());
            original.call(buffers, pose, translucent, state);
        } finally { pose.popPose(); }
    }
}
