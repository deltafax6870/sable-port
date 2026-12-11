package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.AABB;

/** Debug geometry emitted in the native line and POSITION_COLOR quad formats. */
public final class SableShapeRenderer {
    private SableShapeRenderer() {}
    private static final int[][] EDGES = {{0,1},{1,3},{3,2},{2,0},{4,5},{5,7},{7,6},{6,4},{0,4},{1,5},{2,6},{3,7}};
    private static final int[][] FACES = {{4,5,7,6},{1,0,2,3},{5,1,3,7},{0,4,6,2},{6,7,3,2},{0,1,5,4}};

    public static void renderLineBox(PoseStack pose, VertexConsumer output, AABB bounds, float r,float g,float b,float a) {
        float[][] points = corners(bounds);
        for (int[] edge : EDGES) {
            float[] from=points[edge[0]], to=points[edge[1]];
            float dx=to[0]-from[0],dy=to[1]-from[1],dz=to[2]-from[2];
            float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
            if (length==0) continue;
            output.addVertex(pose.last(),from[0],from[1],from[2]).setColor(r,g,b,a)
                    .setNormal(pose.last(),dx/length,dy/length,dz/length).setLineWidth(1);
            output.addVertex(pose.last(),to[0],to[1],to[2]).setColor(r,g,b,a)
                    .setNormal(pose.last(),dx/length,dy/length,dz/length).setLineWidth(1);
        }
    }
    public static void renderLineBox(PoseStack pose, VertexConsumer output, double x0,double y0,double z0,double x1,double y1,double z1,
            float r,float g,float b,float a) {
        renderLineBox(pose,output,new AABB(x0,y0,z0,x1,y1,z1),r,g,b,a);
    }
    public static void renderFilledBox(PoseStack pose, MultiBufferSource buffers, AABB bounds, float r,float g,float b,float a) {
        filledBoxVertices(pose,buffers.getBuffer(RenderTypes.debugFilledBox()),bounds,r,g,b,a);
    }
    public static void filledBoxVertices(PoseStack pose, VertexConsumer output, AABB bounds, float r,float g,float b,float a) {
        float[][] points=corners(bounds);
        for (int[] face:FACES) for (int vertex:face) {
            float[] point=points[vertex];
            output.addVertex(pose.last(),point[0],point[1],point[2]).setColor(r,g,b,a);
        }
    }
    private static float[][] corners(AABB bounds) {
        float[][] points=new float[8][3];
        for (int i=0;i<8;i++) {
            points[i][0]=(float)((i&1)==0?bounds.minX:bounds.maxX);
            points[i][1]=(float)((i&2)==0?bounds.minY:bounds.maxY);
            points[i][2]=(float)((i&4)==0?bounds.minZ:bounds.maxZ);
        }
        return points;
    }
}
