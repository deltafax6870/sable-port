package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlSampler;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import foundry.veil.impl.client.render.shader.block.NativeShaderBlock;
import foundry.veil.mixin.gpu.accessor.RenderTypeSetupAccessor;
import foundry.veil.port.*;
import net.minecraft.client.renderer.rendertype.RenderType;
import java.util.*;

/** Native pipeline state plus genuine UBO ranges for Sable's instanced geometry shader. */
public final class SableFancyDrawScope implements AutoCloseable {
    private final NativeRenderTypeScope state;
    private final List<NativeShaderBlock> blocks = new ArrayList<>();
    public SableFancyDrawScope(RenderType type, ShaderProgram program) {
        state = NativeRenderTypeScope.open(type);
        try {
            program.bind();
            bind(program, "Projection", RenderSystem.getProjectionMatrixBuffer());
            bind(program, "DynamicTransforms", NativeUniformState.boundDynamic());
            bind(program, "Fog", RenderSystem.getShaderFog());
            var globals = RenderSystem.getGlobalSettingsUniform();
            if (globals != null) bind(program, "Globals", globals.slice());
            var setup = ((RenderTypeSetupAccessor) type).veil$getSetup();
            for (var entry : setup.getTextures().entrySet()) {
                var value = entry.getValue();
                program.setTexture(entry.getKey(), org.lwjgl.opengl.GL11C.GL_TEXTURE_2D,
                        NativeRenderTargets.textureId(value.textureView().texture()), ((GlSampler)value.sampler()).getId());
            }
            program.setDefaultUniforms(type.pipeline().getVertexFormatMode());
            var inverse = program.getUniform("SableViewInverse");
            if (inverse != null) inverse.setMatrix(new org.joml.Matrix3f(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getViewRotationMatrix(new org.joml.Matrix4f())).invert());
            program.bindSamplers(0);
        } catch (Throwable failure) {
            try { close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
    private void bind(ShaderProgram program, String name, GpuBufferSlice slice) {
        if (slice == null || !program.hasUniformBlock(name)) return;
        var block = new NativeShaderBlock();
        blocks.add(block);
        block.set(slice);
        VeilRenderSystem.bind(name, block);
        program.setUniformBlock(name, block.getIndex() + foundry.veil.impl.client.render.pipeline.VeilShaderBlockState.RESERVED_BINDINGS);
    }
    @Override public void close() {
        try { ShaderProgram.unbind(); }
        finally { try { blocks.forEach(NativeShaderBlock::free); } finally { state.close(); } }
    }
}
