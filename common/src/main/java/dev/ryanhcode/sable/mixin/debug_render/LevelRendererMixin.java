package dev.ryanhcode.sable.mixin.debug_render;

import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.network.client.ClientSableInterpolationState;
import dev.ryanhcode.sable.network.client.SubLevelSnapshotInterpolator;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.phys.AABB;
import dev.ryanhcode.sable.port.SableDebugGizmos;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Shadow
    private ClientLevel level;

    @Inject(method = "extractLevel", at = @At("TAIL"))
    private void sable$extractDebugBounds(final DeltaTracker deltaTracker, final Camera camera,
                                         final float partialTick, final CallbackInfo ci) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (this.level == null || minecraft.showOnlyReducedInfo()
                || !minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)) {
            return;
        }

        // The frame collector is active during extraction. Coordinates are world-space;
        // the native gizmo renderer applies the camera transform during submission.
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);
        for (final SubLevel subLevel : container.getAllSubLevels()) {
            final BoundingBox3dc bounds = subLevel.boundingBox();
            Gizmos.cuboid(new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX(), bounds.maxY(), bounds.maxZ()), GizmoStyle.stroke(0xb3808080, 1));

            final Pose3dc renderPose = ((ClientSubLevel) subLevel).renderPose();
            final BoundingBox3ic plotBounds = subLevel.getPlot().getBoundingBox();
            final Vector3dc center = renderPose.rotationPoint();
            SableDebugGizmos.orientedBox(new AABB(center.x() - 0.125, center.y() - 0.125, center.z() - 0.125,
                    center.x() + 0.125, center.y() + 0.125, center.z() + 0.125), renderPose, 0xffb3b380);
            SableDebugGizmos.orientedBox(new AABB(plotBounds.minX(), plotBounds.minY(), plotBounds.minZ(),
                    plotBounds.maxX() + 1.0, plotBounds.maxY() + 1.0, plotBounds.maxZ() + 1.0), renderPose, 0xffe68080);

            if (ClientSableInterpolationState.RENDER_INTERPOLATION_BOUNDS) {
                final Vector3d size = bounds.size(new Vector3d());
                final SubLevelSnapshotInterpolator interpolator = ((ClientSubLevel) subLevel).getInterpolator();
                for (final SubLevelSnapshotInterpolator.Snapshot snapshot : interpolator.buffer) {
                    final Vector3dc position = snapshot.pose().position();
                    Gizmos.cuboid(new AABB(position.x() - size.x() / 2, position.y() - size.y() / 2, position.z() - size.z() / 2,
                            position.x() + size.x() / 2, position.y() + size.y() / 2, position.z() + size.z() / 2),
                            GizmoStyle.stroke(0x8000ffff, 1));
                }
            }
        }
    }
}
