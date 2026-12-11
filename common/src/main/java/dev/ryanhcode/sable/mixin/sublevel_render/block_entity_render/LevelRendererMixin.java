package dev.ryanhcode.sable.mixin.sublevel_render.block_entity_render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinhelpers.sublevel_render.vanilla.VanillaSubLevelBlockEntityRenderer;
import dev.ryanhcode.sable.mixinterface.BlockEntityRenderDispatcherExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.SortedSet;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Shadow private ClientLevel level;
    @Shadow @Final private BlockEntityRenderDispatcher blockEntityRenderDispatcher;
    @Shadow @Final private Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress;
    @Shadow @Final private LevelRenderState levelRenderState;
    @Unique private VanillaSubLevelBlockEntityRenderer sable$blockEntities;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void sable$init(CallbackInfo ci) {
        sable$blockEntities = new VanillaSubLevelBlockEntityRenderer(blockEntityRenderDispatcher, destructionProgress);
    }

    @WrapOperation(method = "extractVisibleBlockEntities(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/level/LevelRenderState;Lnet/minecraft/client/renderer/culling/Frustum;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"))
    private BlockEntityRenderState sable$deferPlotEntity(BlockEntityRenderDispatcher dispatcher, BlockEntity entity,
            float partialTick, ModelFeatureRenderer.CrumblingOverlay overlay, Frustum frustum,
            Operation<BlockEntityRenderState> original) {
        return Sable.HELPER.getContainingClient(entity) == null
                ? original.call(dispatcher, entity, partialTick, overlay, frustum) : null;
    }

    @Inject(method = "extractLevel", at = @At("TAIL"))
    private void sable$extract(DeltaTracker tracker, Camera camera, float partialTick, CallbackInfo ci) {
        if (level == null) return;
        var extension = (BlockEntityRenderDispatcherExtension) blockEntityRenderDispatcher;
        Vec3 cameraPos = camera.position();
        sable$blockEntities.beginFrame(levelRenderState, ((LevelRenderer) (Object) this).shouldShowEntityOutlines());
        try {
            var sublevels = SubLevelContainer.getContainer(level).getAllSubLevels();
            SubLevelRenderDispatcher.get().renderBlockEntities(sublevels, sable$blockEntities,
                    cameraPos.x, cameraPos.y, cameraPos.z, partialTick);
            // Native ClientLevel owns off-screen membership; these are absent from section meshes.
            for (BlockEntity entity : level.getGloballyRenderedBlockEntities()) {
                ClientSubLevel sublevel = Sable.HELPER.getContainingClient(entity);
                if (sublevel == null) continue;
                Matrix4f transform = sublevel.getRenderData().getTransformation(cameraPos.x, cameraPos.y, cameraPos.z);
                Vector3dc center = sublevel.renderPose().rotationPoint();
                Vector3f localCamera = transform.invert(new Matrix4f()).transformPosition(new Vector3f());
                extension.sable$setCameraPosition(new Vec3(localCamera.x + center.x(), localCamera.y + center.y(), localCamera.z + center.z()));
                PoseStack stack = new PoseStack();
                stack.mulPose(transform);
                sable$blockEntities.renderSingleBE(entity, stack, partialTick, center.x(), center.y(), center.z());
            }
        } finally {
            extension.sable$setCameraPosition(null);
            sable$blockEntities.endFrame();
        }
    }

    @WrapOperation(method = "submitBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
    private void sable$submit(BlockEntityRenderDispatcher dispatcher, BlockEntityRenderState state, PoseStack stack,
            SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
        sable$blockEntities.submit(state, stack, () -> original.call(dispatcher, state, stack, collector, camera));
    }
}
