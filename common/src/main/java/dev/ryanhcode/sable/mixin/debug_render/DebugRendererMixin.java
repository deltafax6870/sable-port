package dev.ryanhcode.sable.mixin.debug_render;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;

/** Replaces the removed filled-box renderer with posed native cuboid gizmos. */
@Mixin(Gizmos.class)
public class DebugRendererMixin {
    @WrapMethod(method = "cuboid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/gizmos/GizmoStyle;)Lnet/minecraft/gizmos/GizmoProperties;")
    private static GizmoProperties sable$box(BlockPos pos, GizmoStyle style, Operation<GizmoProperties> original) {
        var result = sable$posedBox(pos, 0, style);
        return result == null ? original.call(pos, style) : result;
    }
    @WrapMethod(method = "cuboid(Lnet/minecraft/core/BlockPos;FLnet/minecraft/gizmos/GizmoStyle;)Lnet/minecraft/gizmos/GizmoProperties;")
    private static GizmoProperties sable$inflatedBox(BlockPos pos, float inflation, GizmoStyle style, Operation<GizmoProperties> original) {
        var result = sable$posedBox(pos, inflation, style);
        return result == null ? original.call(pos, inflation, style) : result;
    }
    private static GizmoProperties sable$posedBox(BlockPos pos, float inflation, GizmoStyle style) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client.level == null) return null;
        var sublevel = Sable.HELPER.getContainingClient(pos);
        if (sublevel == null) return null;
        var pose = sublevel.renderPose();
        var box = new AABB(pos).inflate(inflation);
        var corners = new Vec3[8];
        for (int i = 0; i < 8; i++) corners[i] = pose.transformPosition(new Vec3(
                (i&1)==0?box.minX:box.maxX, (i&2)==0?box.minY:box.maxY, (i&4)==0?box.minZ:box.maxZ));
        var indices = new int[][]{{0,4,5,1},{2,3,7,6},{0,1,3,2},{4,6,7,5},{0,2,6,4},{1,5,7,3}};
        var faces = new RectGizmo[6];
        for (int i = 0; i < 6; i++) {
            var f = indices[i]; faces[i] = new RectGizmo(corners[f[0]], corners[f[1]], corners[f[2]], corners[f[3]], style);
        }
        return Gizmos.addGizmo((primitives, alpha) -> { for (var face : faces) face.emit(primitives, alpha); });
    }
}
