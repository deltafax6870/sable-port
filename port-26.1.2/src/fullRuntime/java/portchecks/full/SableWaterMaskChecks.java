package portchecks.full;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.ryanhcode.sable.port.SableMaskPipelines;
import foundry.veil.api.client.render.framebuffer.*;
import foundry.veil.port.NativeProjectionScope;
import net.minecraft.client.renderer.rendertype.*;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL11C.*;

/** Real depth pixels verify both native water-mask pipelines and opposite face culling. */
final class SableWaterMaskChecks {
    static void verify() {
        var target = AdvancedFbo.withSize(8, 8).addColorTextureBuffer().setDepthTextureBuffer().build(true);
        var close = RenderType.create("sable_check_close", RenderSetup.builder(SableMaskPipelines.CLOSE)
                .setOutputTarget(new OutputTarget("sable_check", target::toRenderTarget)).createRenderSetup());
        var far = RenderType.create("sable_check_far", RenderSetup.builder(SableMaskPipelines.FAR)
                .setOutputTarget(new OutputTarget("sable_check", target::toRenderTarget)).createRenderSetup());
        var name = Identifier.parse("sable:isolated_water_mask_check");
        var matrices = RenderSystem.getModelViewStack();
        FramebufferStack.push(name);
        matrices.pushMatrix();
        try (var projection = NativeProjectionScope.open(new Matrix4f(), com.mojang.blaze3d.ProjectionType.ORTHOGRAPHIC)) {
            matrices.identity();
            if (!RenderSystem.getDevice().precompilePipeline(SableMaskPipelines.CLOSE).isValid()
                    || !RenderSystem.getDevice().precompilePipeline(SableMaskPipelines.FAR).isValid())
                throw new AssertionError("Native water mask pipelines did not compile");
            target.clear(); draw(close, false);
            float closeDepth = depth(target);
            if (java.lang.Math.abs(closeDepth - .5F) > .01F) throw new AssertionError("Close water mask did not draw its front face: " + closeDepth);
            target.clear(); draw(far, false);
            if (depth(target) < .99F) throw new AssertionError("Far water mask did not cull the front face");
            target.clear(); draw(far, true);
            float farDepth = depth(target);
            if (java.lang.Math.abs(farDepth - .5F) > .01F) throw new AssertionError("Far water mask did not draw its back face: " + farDepth);
            System.out.println("Verified native water mask depth pixels and opposite face culling");
        } finally {
            matrices.popMatrix(); FramebufferStack.pop(name); target.free();
        }
    }
    private static void draw(RenderType type, boolean reverse) {
        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        float[][] vertices = {{-.75F,-.75F},{.75F,-.75F},{.75F,.75F},{-.75F,.75F}};
        for (int i = 0; i < 4; i++) { var pos = vertices[reverse ? 3-i : i]; builder.addVertex(pos[0], pos[1], 0); }
        type.draw(builder.buildOrThrow());
    }
    private static float depth(AdvancedFbo target) {
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        var values = org.lwjgl.system.MemoryUtil.memAllocFloat(64);
        try {
            com.mojang.blaze3d.opengl.GlStateManager._bindTexture(target.getDepthTextureAttachment().getId());
            glGetTexImage(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT, GL_FLOAT, values);
            return values.get(4*8+4);
        } finally {
            com.mojang.blaze3d.opengl.GlStateManager._bindTexture(previous);
            org.lwjgl.system.MemoryUtil.memFree(values);
        }
    }
}
