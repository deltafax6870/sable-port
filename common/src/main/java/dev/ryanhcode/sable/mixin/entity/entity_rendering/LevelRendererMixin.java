package dev.ryanhcode.sable.mixin.entity.entity_rendering;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.port.SableEntitySnapshots;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class LevelRendererMixin {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
    private EntityRenderState sable$extractPosedEntity(EntityRenderState state, Entity entity, float partialTick) {
        SableEntitySnapshots.capture(state, entity, partialTick);
        return state;
    }
}
