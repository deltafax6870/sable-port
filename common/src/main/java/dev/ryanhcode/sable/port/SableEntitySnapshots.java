package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.mixinhelpers.camera.camera_rotation.EntitySubLevelRotationHelper;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.*;
import java.util.*;

/** Per-extraction immutable transforms; submission never consults a live entity or sublevel. */
public final class SableEntitySnapshots {
    private static final Map<EntityRenderState, Snapshot> STATES = new WeakHashMap<>();
    private SableEntitySnapshots() {}
    public record Snapshot(Quaternionfc orientation, Vector3fc pivot, Vector3fc offset) {}
    public static Snapshot get(EntityRenderState state) { return STATES.get(state); }
    public static void capture(EntityRenderState state, Entity entity, float partialTick) {
        var containing = Sable.HELPER.getContaining(entity);
        Quaternionf rotation = null;
        Vector3f pivot = null, offset = null;
        if (containing instanceof ClientSubLevel client) {
            var pose = client.renderPose(partialTick);
            var position = pose.transformPosition(new Vector3d(state.x, state.y, state.z));
            state.x = position.x; state.y = position.y; state.z = position.z;
            rotation = new Quaternionf(pose.orientation());
        } else {
            var tracking = Sable.HELPER.getTrackingSubLevel(entity);
            if (tracking instanceof ClientSubLevel client && !entity.isPassenger()) {
                var before = tracking.lastPose().transformPositionInverse(new Vector3d(entity.xOld, entity.yOld, entity.zOld));
                var after = tracking.logicalPose().transformPositionInverse(JOMLConversion.toJOML(entity.position()));
                before.lerp(after, partialTick);
                client.renderPose(partialTick).transformPosition(before);
                state.x = before.x; state.y = before.y; state.z = before.z;
            }
            if (EntitySubLevelUtil.shouldKick(entity)) {
                var orientation = EntitySubLevelRotationHelper.getEntityOrientation(entity,
                        sublevel -> ((ClientSubLevel)sublevel).renderPose(), partialTick, EntitySubLevelRotationHelper.Type.ENTITY);
                if (orientation != null) {
                    rotation = new Quaternionf(orientation);
                    var eye = entity.getEyePosition().subtract(entity.position());
                    pivot = new Vector3f((float)eye.x, (float)eye.y, (float)eye.z);
                    var delta = Sable.HELPER.getEyePositionInterpolated(entity, partialTick).subtract(entity.getEyePosition(partialTick));
                    offset = new Vector3f((float)delta.x, (float)delta.y, (float)delta.z);
                }
            }
        }
        if (rotation == null) STATES.remove(state);
        else STATES.put(state, new Snapshot(rotation, pivot == null ? new Vector3f() : pivot, offset == null ? new Vector3f() : offset));
    }
}
