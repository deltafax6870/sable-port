package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.*;
import foundry.veil.port.NativeDrawStates;
import net.minecraft.resources.Identifier;
import static org.lwjgl.opengl.GL11C.*;

/** Native depth-mask pipelines; the far surface keeps its actual front-face culling. */
public final class SableMaskPipelines {
    private SableMaskPipelines(){}
    public static final RenderPipeline CLOSE=RenderPipeline.builder()
        .withLocation(Identifier.parse("sable:water_mask_close"))
        .withVertexShader(Identifier.parse("sable:core/water_mask"))
        .withFragmentShader(Identifier.parse("sable:core/water_mask"))
        .withUniform("Projection",UniformType.UNIFORM_BUFFER)
        .withUniform("DynamicTransforms",UniformType.UNIFORM_BUFFER)
        .withVertexFormat(DefaultVertexFormat.POSITION,VertexFormat.Mode.QUADS)
        .withCull(true).withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL,true))
        .withColorTargetState(ColorTargetState.DEFAULT).build();
    public static final RenderPipeline FAR=CLOSE.toBuilder().withLocation(Identifier.parse("sable:water_mask_far")).build();
    static {
        NativeDrawStates.register(FAR,context->{int previous=glGetInteger(GL_CULL_FACE_MODE);glCullFace(GL_FRONT);return ()->glCullFace(previous);});
    }
}
