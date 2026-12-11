package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.tracks;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.track.TrackTargetingClient;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TrackTargetingClient.class)
public class TrackTargetingClientMixin {
    @Shadow private static BlockPos lastHovered;
    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 0))
    private static void sable$submitTarget(PoseStack pose, double x, double y, double z, Operation<Void> original,
            @Local(argsOnly = true) CameraRenderState camera) {
        sable$translate(pose, x, y, z, camera.pos, original);
    }
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V", ordinal = 0))
    private static void sable$renderLegacyTarget(PoseStack pose, double x, double y, double z, Operation<Void> original,
            @Local(argsOnly = true) Vec3 camera) {
        sable$translate(pose, x, y, z, camera, original);
    }
    private static void sable$translate(PoseStack pose, double x, double y, double z, Vec3 camera, Operation<Void> original) {
        var sublevel = lastHovered == null ? null : Sable.HELPER.getContainingClient(lastHovered);
        if (sublevel == null) { original.call(pose, x, y, z); return; }
        var render = sublevel.renderPose();
        var world = render.transformPosition(Vec3.atLowerCornerOf(lastHovered));
        pose.translate(world.x - camera.x, world.y - camera.y, world.z - camera.z);
        pose.mulPose(new Quaternionf(render.orientation()));
    }
}
