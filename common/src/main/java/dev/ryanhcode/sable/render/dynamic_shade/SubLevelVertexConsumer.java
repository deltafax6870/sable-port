package dev.ryanhcode.sable.render.dynamic_shade;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

/** Preserves the dynamic shader's upward normal for unshaded model quads. */
public final class SubLevelVertexConsumer implements VertexConsumer {
    private final VertexConsumer delegate;
    private boolean verticalNormal;

    public SubLevelVertexConsumer(VertexConsumer delegate) { this.delegate = delegate; }
    @Override public VertexConsumer addVertex(float x, float y, float z) { delegate.addVertex(x,y,z); return this; }
    @Override public VertexConsumer setColor(int r,int g,int b,int a) { delegate.setColor(r,g,b,a); return this; }
    @Override public VertexConsumer setColor(int color) { delegate.setColor(color); return this; }
    @Override public VertexConsumer setUv(float u,float v) { delegate.setUv(u,v); return this; }
    @Override public VertexConsumer setUv1(int u,int v) { delegate.setUv1(u,v); return this; }
    @Override public VertexConsumer setUv2(int u,int v) { delegate.setUv2(u,v); return this; }
    @Override public VertexConsumer setNormal(float x,float y,float z) {
        if (verticalNormal) delegate.setNormal(0,1,0); else delegate.setNormal(x,y,z);
        return this;
    }
    @Override public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }
    @Override public void putBakedQuad(PoseStack.Pose pose,BakedQuad quad,QuadInstance instance) {
        boolean previous = verticalNormal;
        verticalNormal = !quad.materialInfo().shade();
        try { VertexConsumer.super.putBakedQuad(pose,quad,instance); }
        finally { verticalNormal = previous; }
    }
    @Override public void putBlockBakedQuad(float x,float y,float z,BakedQuad quad,QuadInstance instance) {
        boolean previous = verticalNormal;
        verticalNormal = !quad.materialInfo().shade();
        try { VertexConsumer.super.putBlockBakedQuad(x,y,z,quad,instance); }
        finally { verticalNormal = previous; }
    }
}
