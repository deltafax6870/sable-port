package portchecks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.render.dynamic_shade.SubLevelVertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

/** A test-only recording consumer checks actual native quad emission without a graphics context. */
public final class VertexConsumerChecks {
    static int checks;
    static void check(boolean pass, String message) { checks++; if (!pass) throw new AssertionError(message); }
    static final class Recording implements VertexConsumer {
        int vertices, color, light, overlay; float x, y, z, u, v, nx, ny, nz, width; boolean fail;
        public VertexConsumer addVertex(float x,float y,float z) { if(fail) throw new IllegalStateException("test emission failure"); vertices++;this.x=x;this.y=y;this.z=z;return this; }
        public VertexConsumer setColor(int r,int g,int b,int a) { color=(a<<24)|(r<<16)|(g<<8)|b;return this; }
        public VertexConsumer setColor(int c) {color=c;return this;}
        public VertexConsumer setUv(float u,float v) {this.u=u;this.v=v;return this;}
        public VertexConsumer setUv1(int u,int v) {overlay=u|(v<<16);return this;}
        public VertexConsumer setUv2(int u,int v) {light=u|(v<<16);return this;}
        public VertexConsumer setNormal(float x,float y,float z) {nx=x;ny=y;nz=z;return this;}
        public VertexConsumer setLineWidth(float w) {width=w;return this;}
    }
    static BakedQuad quad(boolean shade) {
        var material = new BakedQuad.MaterialInfo(null,null,null,-1,shade,0,true);
        return new BakedQuad(new Vector3f(0,0,0),new Vector3f(1,0,0),new Vector3f(1,1,0),new Vector3f(0,1,0),
                UVPair.pack(0,0),UVPair.pack(1,0),UVPair.pack(1,1),UVPair.pack(0,1),Direction.SOUTH,material);
    }
    public static void main(String[] args) {
        var recording = new Recording(); var consumer = new SubLevelVertexConsumer(recording);
        var instance = new QuadInstance(); instance.setColor(0xff123456);instance.setLightCoords(0x00a000b0);instance.setOverlayCoords(0x00020003);
        consumer.putBlockBakedQuad(3,4,5,quad(false),instance);
        check(recording.vertices==4,"Every quad vertex must be emitted");
        check(recording.nx==0 && recording.ny==1 && recording.nz==0,"Unshaded block quads must point their normals up");
        check(recording.x==3 && recording.y==5 && recording.z==5,"Native vertex positions must retain block offsets");
        check(recording.u==0 && recording.v==1,"Native packed UVs must survive emission");
        check(recording.color==0xff123456 && recording.light==0x00a000b0 && recording.overlay==0x00020003,"Color, lighting and overlay must pass through");
        consumer.putBlockBakedQuad(0,0,0,quad(true),instance);
        check(recording.nx==0 && recording.ny==0 && recording.nz==1,"Shaded quads must retain their face normal");
        var pose = new PoseStack(); pose.translate(2,3,4);
        consumer.putBakedQuad(pose.last(),quad(false),instance);
        check(recording.x==2 && recording.y==4 && recording.z==4,"Pose-transformed quad geometry must pass through");
        check(recording.ny==1 && recording.nz==0,"Unshaded pose-transformed quads must use the vertical normal");
        recording.fail=true;
        try {consumer.putBakedQuad(pose.last(),quad(false),instance);throw new AssertionError("Expected emission failure");}
        catch (IllegalStateException expected) { }
        recording.fail=false; consumer.setNormal(0,0,-1);
        check(recording.nz==-1 && recording.ny==0,"An emission failure must not leak the vertical-normal override");
        consumer.setLineWidth(2.5f);check(recording.width==2.5f,"Native line width must delegate");
        var beforePose = new org.joml.Matrix4f(pose.last().pose());
        int beforeOverlay = instance.overlayCoords();
        dev.ryanhcode.sable.port.SableBlockModels.emitQuad(pose, consumer, 5, 6, 7, quad(false), instance, 0x00070009, null);
        check(recording.x==7 && recording.y==10 && recording.z==11,"Native model-output offsets must compose with the caller's pose");
        check(recording.overlay==0x00070009,"Native model-output overlay must reach emitted vertices");
        check(instance.overlayCoords()==beforeOverlay && pose.last().pose().equals(beforePose),"Native model emission must restore its borrowed pose and overlay");
        recording.fail=true;
        try {dev.ryanhcode.sable.port.SableBlockModels.emitQuad(pose, consumer, 5, 6, 7, quad(false), instance, 11, null);throw new AssertionError("Expected model emission failure");}
        catch (IllegalStateException expected) { }
        recording.fail=false;
        check(instance.overlayCoords()==beforeOverlay && pose.last().pose().equals(beforePose),"Failed model emission must restore pose and overlay");
        check(dev.ryanhcode.sable.port.SableBlockModels.isAxisAligned(quad(true)),"Native integer quad positions must qualify for the existing cube fast path");
        var tilted = new BakedQuad(new Vector3f(0.25f,0,0),new Vector3f(1,0,0),new Vector3f(1,1,0),new Vector3f(0,1,0),0,0,0,0,Direction.SOUTH,quad(true).materialInfo());
        check(!dev.ryanhcode.sable.port.SableBlockModels.isAxisAligned(tilted),"Fractional native quad positions must not enter the cube fast path");
        var geometry = new Recording();
        var geometryPose = new PoseStack(); geometryPose.translate(5,6,7);
        dev.ryanhcode.sable.port.SableShapeRenderer.renderLineBox(geometryPose,geometry,new net.minecraft.world.phys.AABB(-1,-2,-3,1,2,3),1,0,0,1);
        check(geometry.vertices==24 && geometry.width==1,"Native debug box must emit all twelve independent line edges");
        check(Float.isFinite(geometry.nx) && Float.isFinite(geometry.ny) && Float.isFinite(geometry.nz),"Debug line normals must be finite");
        geometry.vertices=0;
        dev.ryanhcode.sable.port.SableShapeRenderer.filledBoxVertices(geometryPose,geometry,new net.minecraft.world.phys.AABB(-1,-2,-3,1,2,3),0,1,0,1);
        check(geometry.vertices==24 && geometry.color==0xff00ff00,"Native filled debug box must emit six colored quads");
        check(geometry.x==4 && geometry.y==4 && geometry.z==10,"Debug box coordinates must use the caller's pose");
        var gizmos = new java.util.ArrayList<net.minecraft.gizmos.Gizmo>();
        var rotatedPose = new dev.ryanhcode.sable.companion.math.Pose3d(
                new org.joml.Vector3d(100,200,300),new org.joml.Quaterniond().rotateZ(Math.PI/2),
                new org.joml.Vector3d(10,20,30),new org.joml.Vector3d(1));
        var localBox = new net.minecraft.world.phys.AABB(9,18,27,11,22,33);
        try (var collection = net.minecraft.gizmos.Gizmos.withCollector(gizmo -> {
            gizmos.add(gizmo); return net.minecraft.gizmos.GizmoCollector.IGNORED;
        })) {
            dev.ryanhcode.sable.port.SableDebugGizmos.orientedBox(localBox,rotatedPose,0xff123456);
        }
        check(gizmos.size()==12,"Oriented outlines must reach the native collector as twelve edges");
        var endpoints = new java.util.HashSet<net.minecraft.world.phys.Vec3>();
        for (var gizmo : gizmos) {
            var line = (net.minecraft.gizmos.LineGizmo) gizmo;
            check(line.color()==0xff123456 && line.width()==1,"Gizmo edge styling must survive extraction");
            endpoints.add(line.start());endpoints.add(line.end());
        }
        check(endpoints.size()==8,"Oriented outlines must share exactly eight transformed corners");
        check(endpoints.stream().allMatch(v -> Math.abs(Math.abs(v.x-100)-2)<1e-9
                && Math.abs(Math.abs(v.y-200)-1)<1e-9 && Math.abs(Math.abs(v.z-300)-3)<1e-9),
                "Rotation around a nonzero local center must preserve world position and swap X/Y extents");
        try {
            dev.ryanhcode.sable.port.SableDebugGizmos.orientedBox(localBox,rotatedPose,0);
            throw new AssertionError("Outlines emitted outside extraction must fail instead of leaking into another frame");
        } catch (IllegalStateException expected) { }
        var framePoses = new dev.ryanhcode.sable.port.ExtractedPoses<Object>();
        Object stateKey = new String("same-value");
        Object otherKey = new String("same-value");
        PoseStack extraction = new PoseStack(); extraction.translate(5,6,7);
        extraction.scale(2,3,4);
        var extractedMatrix = new org.joml.Matrix4f(extraction.last().pose());
        var extractedNormal = new org.joml.Matrix3f(extraction.last().normal());
        framePoses.put(stateKey,extraction.last());
        extraction.translate(100,200,300);
        PoseStack submission = new PoseStack();submission.translate(-7,-8,-9);
        var callerMatrix = new org.joml.Matrix4f(submission.last().pose());
        framePoses.submit(stateKey,submission,() -> {
            check(submission.last().pose().equals(extractedMatrix),"Deferred rendering must use the extraction snapshot despite later mutations");
            check(submission.last().normal().equals(extractedNormal),"Nonuniform-scale normal transforms must survive extraction");
        });
        check(submission.last().pose().equals(callerMatrix),"Submission must restore the caller's transform");
        framePoses.submit(otherKey,submission,() -> check(submission.last().pose().equals(callerMatrix),
                "Equal-valued but distinct states must never share a transform"));
        try {
            framePoses.submit(stateKey,submission,() -> {throw new IllegalStateException("submission fixture failure");});
            throw new AssertionError("Submission failure must propagate");
        } catch (IllegalStateException expected) { }
        check(submission.last().pose().equals(callerMatrix),"A failing deferred renderer must restore the caller's transform");
        framePoses.clear();
        framePoses.submit(stateKey,submission,() -> check(submission.last().pose().equals(callerMatrix),
                "A new frame must not inherit old render-state transforms"));
        System.out.println(checks+" native geometry and frame-pose checks passed");
    }
}
