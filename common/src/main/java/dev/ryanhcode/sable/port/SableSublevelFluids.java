package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.math.*;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.*;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.neoforged.neoforge.fluids.FluidType;
import org.joml.*;
import java.util.function.Predicate;

/** Adds posed fluid cells to the genuine native trackers before vanilla applies currents. */
public final class SableSublevelFluids {
    private SableSublevelFluids() {}
    public static void update(Entity entity, EntityFluidInteraction interaction, Predicate<FluidType> push) {
        var level = entity.level();
        var occlusion = WaterOcclusionContainer.getContainer(level);
        if (occlusion != null && (occlusion.isOccluded(entity.position()) || occlusion.isOccluded(entity.getBoundingBox().getCenter()))) return;
        var box = entity.getFluidInteractionBox();
        if (box == null) return;
        var global = new BoundingBox3d(box);
        var local = new BoundingBox3d();
        for (var sublevel : Sable.HELPER.getAllIntersecting(level, global)) {
            var pose = sublevel.lastPose();
            global.transformInverse(pose, local);
            var sink = ((LevelExtension)level).sable$getJOMLSink();
            var orientation = pose.orientation().conjugate(new Quaterniond());
            orientation.rotateY(SubLevelEntityCollision.getHitBoxYaw(pose));
            var playerBox = new OrientedBoundingBox3d(pose.transformPositionInverse(global.center(new Vector3d())), global.size(new Vector3d()), orientation, sink);
            var fluidBox = new OrientedBoundingBox3d(new Vector3d(), new Vector3d(1), JOMLConversion.QUAT_IDENTITY, sink);
            double minY = Double.POSITIVE_INFINITY;
            for (var vertex : playerBox.vertices(sink.a)) minY = java.lang.Math.min(minY, vertex.y);
            var eye = pose.transformPositionInverse(entity.getEyePosition());
            var pos = new BlockPos.MutableBlockPos();
            for (int x = Mth.floor(local.minX); x < Mth.ceil(local.maxX); x++)
                for (int y = Mth.floor(local.minY); y < Mth.ceil(local.maxY); y++)
                    for (int z = Mth.floor(local.minZ); z < Mth.ceil(local.maxZ); z++) {
                        pos.set(x, y, z);
                        var fluid = level.getFluidState(pos);
                        if (fluid.isEmpty()) continue;
                        double top = y + fluid.getHeight(level, pos);
                        if (top < minY) continue;
                        fluidBox.getPosition().set(x + .5, y + .5, z + .5);
                        fluidBox.getDimensions().set(1, top - y, 1);
                        fluidBox.getPosition().y = y + (top - y) * .5;
                        if (!(OrientedBoundingBox3d.sat(playerBox, fluidBox).lengthSquared() > 0)) continue;
                        var type = fluid.getFluidType();
                        var tracker = ((NativeFluidInteractionAccess)interaction).sable$getFluidTracker(type);
                        tracker.idleTicks = 0;
                        tracker.height = java.lang.Math.max(top - minY, tracker.height);
                        if (eye.x >= x && eye.x < x + 1 && eye.z >= z && eye.z < z + 1 && eye.y >= y && eye.y <= top)
                            tracker.eyesInside = true;
                        if (push.test(type)) {
                            var flow = fluid.getFlow(level, pos);
                            if (tracker.height < .4) flow = flow.scale(tracker.height);
                            tracker.accumulateCurrent(pose.transformNormal(flow));
                        }
                        if (Sable.HELPER.getTrackingSubLevel(entity) == null && Sable.HELPER.getContaining(entity) != sublevel)
                            ((EntityMovementExtension)entity).sable$setTrackingSubLevel(sublevel);
                    }
        }
    }
}
