package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.mixinterface.BlockEntityRenderDispatcherExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaSingleSubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.fancy.FancySubLevelRenderData;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Shares extraction semantics between both mesh backends. */
public final class SableBlockEntityExtraction {
    private SableBlockEntityExtraction() { }

    public static void extract(Iterable<ClientSubLevel> sublevels,
            SubLevelRenderDispatcher.BlockEntityRenderer renderer,
            double cameraX, double cameraY, double cameraZ, float partialTick) {
        var dispatcher = (BlockEntityRenderDispatcherExtension) renderer.getBlockEntityRenderDispatcher();
        PoseStack stack = new PoseStack();
        try {
            for (ClientSubLevel sublevel : sublevels) {
                var data = sublevel.getRenderData();
                var center = sublevel.renderPose().rotationPoint();
                Matrix4f transform = data.getTransformation(cameraX, cameraY, cameraZ);
                Vector3f localCamera = transform.invert(new Matrix4f()).transformPosition(new Vector3f());
                dispatcher.sable$setCameraPosition(new Vec3(localCamera.x + center.x(), localCamera.y + center.y(), localCamera.z + center.z()));
                stack.setIdentity();
                stack.mulPose(transform);
                if (data instanceof VanillaChunkedSubLevelRenderData chunked) {
                    for (var section : chunked.allRenderSections()) {
                        renderer.renderBlockEntities(section.getSectionMesh().getRenderableBlockEntities(), stack,
                                partialTick, center.x(), center.y(), center.z());
                    }
                } else if (data instanceof VanillaSingleSubLevelRenderData single) {
                    var entity = single.getRenderBlockEntity();
                    if (entity != null) renderer.renderSingleBE(entity, stack, partialTick, center.x(), center.y(), center.z());
                } else if (data instanceof FancySubLevelRenderData fancy) {
                    for (var section : fancy.allRenderSections()) {
                        renderer.renderBlockEntities(section.getCompiledSection().getRenderableBlockEntities(), stack,
                                partialTick, center.x(), center.y(), center.z());
                    }
                }
            }
        } finally {
            dispatcher.sable$setCameraPosition(null);
        }
    }
}
