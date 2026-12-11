package dev.ryanhcode.sable.mixin.sublevel_render.impl.vanilla;

import dev.ryanhcode.sable.port.SableTerrainPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuSampler;
import foundry.veil.api.client.render.VeilRenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsToRenderMixin {
    @Inject(method = "renderGroup", at = @At("TAIL"))
    private void sable$renderPosedSections(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var position = camera.position();
        SableTerrainPass.render(group, new Matrix4f(RenderSystem.getModelViewMatrix()),
                new Matrix4f(foundry.veil.port.NativeUniformState.projection()), position.x, position.y, position.z);
    }
}
