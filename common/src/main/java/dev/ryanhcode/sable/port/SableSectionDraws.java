package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import foundry.veil.mixin.gpu.accessor.RenderTypeSetupAccessor;
import foundry.veil.port.NativeDrawStates;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.*;
import java.util.*;

/** Draws native section allocations with independent posed DynamicTransforms uniforms. */
public final class SableSectionDraws {
    private SableSectionDraws() {}

    public static void draw(RenderType type, SectionRenderDispatcher dispatcher,
            Iterable<SectionRenderDispatcher.RenderSection> sections, Pose3dc pose,
            Matrix4f view, double cameraX, double cameraY, double cameraZ) {
        if (SableCustomLayers.contains(type)) {
            var matrices = RenderSystem.getModelViewStack();
            int oldVao = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL30C.GL_VERTEX_ARRAY_BINDING);
            int oldBuffer = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER_BINDING);
            matrices.pushMatrix();
            dispatcher.lock();
            try {
                for (var section : sections) {
                    if (!(section.getSectionMesh() instanceof foundry.veil.port.CustomChunkLayers.Section extension)) continue;
                    var mesh = extension.veil$customMeshes().get(type);
                    if (mesh == null) continue;
                    var origin = section.getRenderOrigin();
                    var translated = new Vector3d(origin.getX(), origin.getY(), origin.getZ());
                    pose.transformPosition(translated).sub(cameraX, cameraY, cameraZ);
                    matrices.set(view).translate((float) translated.x, (float) translated.y, (float) translated.z)
                            .rotate(new Quaternionf(pose.orientation()));
                    mesh.draw(type);
                }
            } finally {
                dispatcher.unlock(); matrices.popMatrix();
                org.lwjgl.opengl.GL30C.glBindVertexArray(oldVao);
                org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER, oldBuffer);
            }
            return;
        }
        var layer = SableBlockModels.terrainLayer(type);
        var draws = new ArrayList<RenderPass.Draw<GpuBufferSlice[]>>();
        var transforms = new ArrayList<net.minecraft.client.renderer.DynamicUniforms.Transform>();
        var rotation = new Quaternionf(pose.orientation());
        var modelView = new Matrix4f(view).rotate(rotation);
        int maxIndices = 0;
        dispatcher.lock();
        try {
            for (var section : sections) {
                var mesh = section.getSectionMesh();
                var draw = mesh.getSectionDraw(layer);
                if (draw == null || draw.indexCount() == 0) continue;
                var slice = dispatcher.getRenderSectionSlice(mesh, layer);
                if (slice == null) continue;
                var origin = section.getRenderOrigin();
                var translated = new Vector3d(origin.getX(), origin.getY(), origin.getZ());
                pose.transformPosition(translated);
                translated.sub(cameraX, cameraY, cameraZ);
                pose.orientation().transformInverse(translated);
                var indexBuffer = draw.hasCustomIndexBuffer() ? slice.indexBuffer() : null;
                if (draw.hasCustomIndexBuffer() && indexBuffer == null) continue;
                int firstIndex = indexBuffer == null ? 0 : java.lang.Math.toIntExact(slice.indexBufferOffset() / draw.indexType().bytes);
                int baseVertex = java.lang.Math.toIntExact(slice.vertexBufferOffset() / type.pipeline().getVertexFormat().getVertexSize());
                int uniformIndex = transforms.size();
                transforms.add(new net.minecraft.client.renderer.DynamicUniforms.Transform(modelView,
                        new Vector4f(1, 1, 1, 1), new Vector3f(translated), new Matrix4f()));
                draws.add(new RenderPass.Draw<>(0, slice.vertexBuffer(), indexBuffer,
                        indexBuffer == null ? null : draw.indexType(), firstIndex, draw.indexCount(), baseVertex,
                        (uniforms, uploader) -> uploader.upload("DynamicTransforms", uniforms[uniformIndex])));
                if (indexBuffer == null) maxIndices = java.lang.Math.max(maxIndices, draw.indexCount());
            }
            if (draws.isEmpty()) return;
            var uniforms = RenderSystem.getDynamicUniforms().writeTransforms(transforms.toArray(net.minecraft.client.renderer.DynamicUniforms.Transform[]::new));
            if (layer == net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT) Collections.reverse(draws);
            var sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            var defaultIndices = maxIndices == 0 ? null : sequential.getBuffer(maxIndices);
            var setup = ((RenderTypeSetupAccessor) type).veil$getSetup();
            var target = type.outputTarget().getRenderTarget();
            var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
            var depth = target.useDepth ? (RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView()) : null;
            try (var scope = NativeDrawStates.enter(type);
                 var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                         () -> "Sable posed sections", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
                pass.setPipeline(type.pipeline());
                RenderSystem.bindDefaultUniforms(pass);
                for (var entry : setup.getTextures().entrySet())
                    pass.bindTexture(entry.getKey(), entry.getValue().textureView(), entry.getValue().sampler());
                pass.drawMultipleIndexed(draws, defaultIndices, maxIndices == 0 ? null : sequential.type(),
                        List.of("DynamicTransforms"), uniforms);
            }
        } finally {
            dispatcher.unlock();
        }
    }
}
