package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.opengl.*;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.VertexFormat;
import foundry.veil.api.client.render.framebuffer.AdvancedFboTextureAttachment;
import foundry.veil.api.client.render.shader.uniform.UniformView;
import foundry.veil.ext.*;
import foundry.veil.port.NativeRenderTargets;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import java.util.*;
import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL13C.*;
import static org.lwjgl.opengl.GL20C.*;
import static org.lwjgl.opengl.GL30C.*;
import static org.lwjgl.opengl.GL33C.*;

/** Borrowed, live native pipeline program. Custom sampler bindings unwind with their draw scope. */
public final class SableNativeProgram implements AutoCloseable {
    private final RenderPipeline pipeline;
    private final GlProgram program;
    private final int id;
    private final foundry.veil.api.client.render.shader.program.ShaderProgram external;
    private final Map<String,SamplerBinding> bindings=new LinkedHashMap<>();
    private SableNativeProgram(RenderPipeline pipeline,GlProgram program){this.pipeline=pipeline;this.program=program;this.external=null;id=program.getProgramId();}
    private SableNativeProgram(RenderPipeline pipeline, foundry.veil.api.client.render.shader.program.ShaderProgram external) {
        this.pipeline=pipeline;this.program=null;this.external=external;this.id=external.getProgram();
    }
    public static SableNativeProgram of(RenderType type){
        if (type instanceof foundry.veil.api.client.render.rendertype.VeilRenderType.ComposedRenderType composed
                && composed.state().shaderState() instanceof foundry.veil.impl.client.render.pipeline.ShaderProgramShard shard) {
            var shader=foundry.veil.api.client.render.VeilRenderSystem.renderer().getShaderManager().getShader(shard.getShader());
            if (shader==null || !shader.isValid()) throw new IllegalStateException("Custom terrain program is unavailable: "+shard.getShader());
            return new SableNativeProgram(type.pipeline(),shader);
        }
        return of(type.pipeline());
    }
    public static SableNativeProgram of(RenderPipeline pipeline){
        var compiled=RenderSystem.getDevice().precompilePipeline(pipeline);
        if(!compiled.isValid() || !(compiled instanceof GlRenderPipeline gl))throw new IllegalStateException("Sublevel pipeline did not compile: "+pipeline.getLocation());
        return new SableNativeProgram(gl.info(),gl.program());
    }
    public int getId(){if(!alive())throw new IllegalStateException("Native sublevel program was replaced");return id;}
    public String getName(){var name=external==null?pipeline.getLocation():external.getName();return name.getNamespace()+"/"+name.getPath();}
    public String cacheKey(){return getName()+"/"+Integer.toUnsignedString(id)+"_"+Integer.toUnsignedString(pipeline.getShaderDefines().hashCode());}
    public VertexFormat getVertexFormat(){return pipeline.getVertexFormat();}
    public RenderPipeline pipeline(){return pipeline;}
    public UniformView getUniform(String name){getId();return external==null?((ScalarProgramExtension)program).veil$getScalarUniform(name):foundry.veil.api.client.render.VeilRenderBridge.toShaderInstance(external).getUniform(name);}
    private boolean alive(){try{return (external==null?program.getProgramId()==id:external.isValid() && external.getProgram()==id) && glIsProgram(id) && glGetProgrami(id,GL_DELETE_STATUS)==GL_FALSE;}catch(IllegalStateException failure){return false;}}
    public void setSampler(String name,Object source){
        var uniform=getUniform(name);if(uniform==null)return;
        int target=GL_TEXTURE_2D,texture;
        if(source instanceof AdvancedFboTextureAttachment attachment){target=attachment.getTextureTarget();texture=attachment.getId();}
        else if(source instanceof AbstractTexture actual){target=((AbstractTextureExtension)actual).getTextureTarget();texture=AbstractTextureExtension.textureId(actual);}
        else if(source instanceof GpuTextureView view){texture=NativeRenderTargets.textureId(view.texture());if((view.texture().usage()&GpuTexture.USAGE_CUBEMAP_COMPATIBLE)!=0)target=GL_TEXTURE_CUBE_MAP;}
        else if(source instanceof GpuTexture actual){texture=NativeRenderTargets.textureId(actual);if((actual.usage()&GpuTexture.USAGE_CUBEMAP_COMPATIBLE)!=0)target=GL_TEXTURE_CUBE_MAP;}
        else if(source instanceof Integer raw)texture=raw;
        else throw new IllegalArgumentException("Unsupported native sampler source");
        int active=glGetInteger(GL_ACTIVE_TEXTURE);
        try{
            var previous=bindings.get(name);
            int unit=previous==null?glGetInteger(GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS)-1-bindings.size():previous.unit;
            if(unit<pipeline.getSamplers().size())throw new IllegalStateException("No native texture units remain for sublevel effects");
            glActiveTexture(GL_TEXTURE0+unit);
            if(previous==null){
                int location=glGetUniformLocation(id,name);int binding=switch(target){case GL_TEXTURE_2D->GL_TEXTURE_BINDING_2D;case GL_TEXTURE_CUBE_MAP->GL_TEXTURE_BINDING_CUBE_MAP;case GL_TEXTURE_2D_ARRAY->GL_TEXTURE_BINDING_2D_ARRAY;default->throw new UnsupportedOperationException("Unsupported sublevel sampler target");};
                previous=new SamplerBinding(unit,target,glGetInteger(binding),glGetInteger(GL_SAMPLER_BINDING),location,glGetUniformi(id,location));bindings.put(name,previous);
            }else if(previous.target!=target)throw new IllegalArgumentException("Sampler target changed within one draw scope");
            glBindTexture(target,texture);
            glBindSampler(unit,((GlSampler)RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)).getId());uniform.set(unit);
        }finally{glActiveTexture(active);}
    }
    @Override public void close(){
        int active=glGetInteger(GL_ACTIVE_TEXTURE);
        try{
            var values=new ArrayList<>(bindings.entrySet());Collections.reverse(values);
            for(var entry:values){var old=entry.getValue();glActiveTexture(GL_TEXTURE0+old.unit);glBindTexture(old.target,old.texture);glBindSampler(old.unit,old.sampler);
                if(alive()){var uniform=getUniform(entry.getKey());if(uniform!=null)uniform.set(old.uniform);}}
        }finally{bindings.clear();glActiveTexture(active);}
    }
    private record SamplerBinding(int unit,int target,int texture,int sampler,int location,int uniform){}
}
