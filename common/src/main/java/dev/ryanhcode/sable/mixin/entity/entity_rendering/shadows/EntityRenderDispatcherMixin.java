package dev.ryanhcode.sable.mixin.entity.entity_rendering.shadows;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.mixinhelpers.entity.entity_rendering.shadows.SubLevelEntityShadowRenderer;
import foundry.veil.impl.client.necromancer.render.RecordedNecromancerFrame;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extracts real projected shadow vertices; delayed draws contain no entity references. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Unique private final java.util.Map<EntityRenderState, RecordedNecromancerFrame> sable$shadows = new java.util.WeakHashMap<>();
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState sable$extractShadows(EntityRenderState state, Entity entity, float partialTick) {
        sable$shadows.remove(state);
        if (state.isInvisible || state.shadowRadius <= 0) return state;
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(entity.level());
        if (container == null || container.getAllSubLevels().isEmpty()) return state;
        float strength = (float)(1.0 - state.distanceToCameraSq / 256.0);
        if (strength <= 0) return state;
        var frame = new RecordedNecromancerFrame();
        var type = RenderTypes.entityShadow(Identifier.withDefaultNamespace("textures/misc/shadow.png"));
        SubLevelEntityShadowRenderer.renderEntityShadowOnSubLevels(entity, strength, partialTick, state.shadowRadius,
                frame.getBuffer(type), new PoseStack().last());
        sable$shadows.put(state, frame);
        return state;
    }
    @Inject(method = "submit", at = @At("TAIL"))
    private void sable$submitShadows(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
            PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci) {
        var frame = sable$shadows.get(state);
        if (frame == null) return;
        pose.pushPose();
        try { pose.translate(x, y, z); frame.submit(pose, collector); }
        finally { pose.popPose(); }
    }
}
