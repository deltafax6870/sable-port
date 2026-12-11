package dev.ryanhcode.sable.mixin.sublevel_render.impl.vanilla.water_occlusion;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuSampler;
import dev.ryanhcode.sable.SableClient;
import dev.ryanhcode.sable.port.SableNativeProgram;
import foundry.veil.port.NativeUniformState;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.spongepowered.asm.mixin.Mixin;
import java.util.*;

/** Water masks surround the actual native terrain pass; sampler state is restored afterward. */
@Mixin(ChunkSectionsToRender.class)
public abstract class LevelRendererMixin {
    @WrapMethod(method = "renderGroup")
    private void sable$waterMask(ChunkSectionLayerGroup group, GpuSampler sampler, Operation<Void> original) {
        if (!Arrays.asList(group.layers()).contains(ChunkSectionLayer.TRANSLUCENT)) {
            original.call(group, sampler);
            return;
        }
        SableClient.WATER_OCCLUSION_RENDERER.preRenderTranslucent(RenderSystem.getModelViewMatrix(), NativeUniformState.projection());
        try (var shader = SableNativeProgram.of(ChunkSectionLayer.TRANSLUCENT.pipeline())) {
            SableClient.WATER_OCCLUSION_RENDERER.setupTranslucentShader(shader);
            original.call(group, sampler);
        }
    }
}
