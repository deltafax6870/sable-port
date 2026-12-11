package dev.ryanhcode.sable.mixin.block_decal_render;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extracts posed crack decals, then submits them without live sublevel lookups. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow private ClientLevel level;
    @Unique private final java.util.Map<BlockBreakingRenderState, sable$Decal> sable$decals = new java.util.IdentityHashMap<>();
    @Unique private record sable$Decal(Vec3 position, Quaternionf rotation) {}
    @Inject(method = "extractBlockDestroyAnimation", at = @At("HEAD"))
    private void sable$beginDecals(Camera camera, LevelRenderState state, CallbackInfo ci) { sable$decals.clear(); }
    @WrapOperation(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;distToCenterSqr(DDD)D"))
    private double sable$decalRange(BlockPos pos, double x, double y, double z, Operation<Double> original) {
        return Sable.HELPER.distanceSquaredWithSubLevels(level, Vec3.atCenterOf(pos), x, y, z);
    }
    @WrapOperation(method = "extractBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean sable$extractDecal(java.util.List list, Object value, Operation<Boolean> original) {
        var state = (BlockBreakingRenderState)value;
        var sublevel = Sable.HELPER.getContaining(level, state.blockPos());
        if (sublevel instanceof ClientSubLevel client) {
            var pose = client.renderPose();
            sable$decals.put(state, new sable$Decal(pose.transformPosition(Vec3.atLowerCornerOf(state.blockPos())), new Quaternionf(pose.orientation())));
        }
        return original.call(list, value);
    }
    @WrapOperation(method = "submitBlockDestroyAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitBreakingBlockModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;JI)V"))
    private void sable$submitDecal(SubmitNodeCollector collector, PoseStack pose, BlockStateModel model, long seed, int progress,
            Operation<Void> original, @Local BlockBreakingRenderState state, @Local(argsOnly = true) LevelRenderState levelState) {
        var decal = sable$decals.get(state);
        if (decal == null) { original.call(collector, pose, model, seed, progress); return; }
        var camera = levelState.cameraRenderState.pos;
        var pos = state.blockPos();
        pose.pushPose();
        try {
            pose.translate(decal.position.x - camera.x - (pos.getX() - camera.x),
                    decal.position.y - camera.y - (pos.getY() - camera.y), decal.position.z - camera.z - (pos.getZ() - camera.z));
            pose.mulPose(decal.rotation);
            original.call(collector, pose, model, seed, progress);
        } finally { pose.popPose(); }
    }
}
