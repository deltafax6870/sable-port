package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Emits oriented sublevel outlines into the native extraction-time gizmo collector. */
public final class SableDebugGizmos {
    private SableDebugGizmos() { }

    public static void orientedBox(AABB bounds, Pose3dc pose, int color) {
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < corners.length; i++) {
            corners[i] = pose.transformPosition(new Vec3(
                    (i & 1) == 0 ? bounds.minX : bounds.maxX,
                    (i & 2) == 0 ? bounds.minY : bounds.maxY,
                    (i & 4) == 0 ? bounds.minZ : bounds.maxZ));
        }
        for (int i = 0; i < corners.length; i++) {
            for (int axis = 1; axis <= 4; axis <<= 1) {
                if ((i & axis) == 0) {
                    Gizmos.line(corners[i], corners[i | axis], color, 1);
                }
            }
        }
    }
}
