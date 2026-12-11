package dev.ryanhcode.sable.mixin.loaded_chunk_debug;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.SableClientConfig;
import dev.ryanhcode.sable.mixinhelpers.loaded_chunk_debug.SableChunkDebugRenderer;
import dev.ryanhcode.sable.port.SableGizmoLines;
import net.minecraft.client.renderer.debug.ChunkBorderRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.debug.DebugValueAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkBorderRenderer.class)
public class ChunkBorderRendererMixin {
    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
    private void sable$loadedChunkGizmos(double x, double y, double z, DebugValueAccess debug,
            Frustum frustum, float partialTick, CallbackInfo ci) {
        if (!SableClientConfig.DEBUG_DRAW_LOADED_CHUNKS.getAsBoolean()) return;
        var lines = new SableGizmoLines();
        SableChunkDebugRenderer.render(new PoseStack(), type -> lines, 0, 0, 0);
        lines.flush();
        ci.cancel();
    }
}
