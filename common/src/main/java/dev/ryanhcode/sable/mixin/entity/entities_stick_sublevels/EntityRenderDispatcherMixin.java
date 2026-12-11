package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.*;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.gizmos.*;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Entity debug boxes use the extraction-time world-space gizmo collector. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState sable$extractDebugBoxes(EntityRenderState state, Entity entity, float partialTick) {
        var client = Minecraft.getInstance();
        if (client.showOnlyReducedInfo() || !client.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)) return state;
        var plotPosition = ((EntityStickExtension)entity).sable$getPlotPosition();
        if (plotPosition != null && Sable.HELPER.getContaining(entity.level(), plotPosition) instanceof ClientSubLevel sublevel) {
            var pos = sublevel.renderPose(partialTick).transformPosition(plotPosition);
            Gizmos.cuboid(entity.getType().getSpawnAABB(pos.x, pos.y, pos.z), GizmoStyle.stroke(0x3300ff00, 1));
            if (entity instanceof LivingEntityStickExtension living) {
                var target = sublevel.renderPose(partialTick).transformPosition(living.sable$getLerpTarget());
                Gizmos.cuboid(entity.getType().getSpawnAABB(target.x, target.y, target.z), GizmoStyle.stroke(0x33ff00ff, 1));
            }
        }
        if (Sable.HELPER.getTrackingSubLevel(entity) instanceof ClientSubLevel tracking) {
            var bounds = entity.getBoundingBox();
            Gizmos.cuboid(bounds, GizmoStyle.stroke(0x66ffff00, 1));
        }
        return state;
    }
}
