package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/** Converts legacy paired line vertices into real extraction-time world-space gizmos. */
public final class SableGizmoLines implements VertexConsumer {
    private Vec3 first, second;
    private int color = -1;
    private float width = 1;
    @Override public VertexConsumer addVertex(float x, float y, float z) {
        if (second != null) flush();
        if (first == null) first = new Vec3(x, y, z); else second = new Vec3(x, y, z);
        return this;
    }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { color = (a&255)<<24 | (r&255)<<16 | (g&255)<<8 | b&255; return this; }
    @Override public VertexConsumer setColor(int value) { color = value; return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    @Override public VertexConsumer setLineWidth(float value) { width = value; return this; }
    public void flush() {
        if (second != null) Gizmos.line(first, second, color, width);
        first = second = null;
    }
}
