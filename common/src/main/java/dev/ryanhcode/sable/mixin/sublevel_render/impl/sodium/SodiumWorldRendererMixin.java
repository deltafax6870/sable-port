package dev.ryanhcode.sable.mixin.sublevel_render.impl.sodium;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import foundry.veil.api.client.render.VeilRenderBridge;
import foundry.veil.api.client.render.rendertype.VeilRenderType;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DeferMode;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import com.mojang.blaze3d.textures.GpuSampler;
import org.joml.Matrix4fc;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;
import java.util.Objects;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
public abstract class SodiumWorldRendererMixin {

    @Shadow
    private ClientLevel level;

    /**
     * @author RyanH
     * @reason Account for sub-levels in the visible chunk count
     */
    @ModifyReturnValue(method = "getVisibleChunkCount", at = @At("RETURN"))
    public int getVisibleChunkCount(final int original) {
        int sum = original;

        final Iterable<ClientSubLevel> sublevels = SubLevelContainer.getContainer(this.level).getAllSubLevels();
        for (final ClientSubLevel sublevel : sublevels) {
            sum += sublevel.getRenderData().getVisibleSectionCount();
        }

        return sum;
    }

    @Inject(method = "setupTerrain", at = @At("TAIL"))
    public void sable$setupTerrain(final Camera camera, final Viewport viewport, final net.caffeinemc.mods.sodium.client.util.FogParameters fog, final boolean spectator, final boolean updateChunksImmediately, final Matrix4f projection, final CallbackInfo ci) {
        final SubLevelRenderDispatcher dispatcher = SubLevelRenderDispatcher.get();

        var cameraPosition = camera.position();
        var levels = SubLevelContainer.getContainer(this.level);
        if (levels != null) dispatcher.updateCulling(levels.getAllSubLevels(), cameraPosition.x, cameraPosition.y, cameraPosition.z,
                VeilRenderBridge.create(camera.getCullFrustum()), spectator);
        dispatcher.preRenderChunks(camera);

        final Iterable<ClientSubLevel> sublevels = SubLevelContainer.getContainer(this.level).getAllSubLevels();
        final RenderRegionCache renderRegionCache = new RenderRegionCache();

        final DeferMode buildDeferMode = SodiumClientMod.options().performance.chunkBuildDeferMode;
        final PrioritizeChunkUpdates chunkUpdates = buildDeferMode == DeferMode.ALWAYS ? PrioritizeChunkUpdates.NONE : PrioritizeChunkUpdates.NEARBY;
        for (final ClientSubLevel sublevel : sublevels) {
            sublevel.getRenderData().compileSections(chunkUpdates, renderRegionCache, camera);
        }
    }

    @Inject(method = "scheduleRebuildForChunk(IIIZ)V", at = @At("TAIL"))
    public void sable$scheduleRebuildForChunk(final int x, final int y, final int z, final boolean playerChanged, final CallbackInfo ci) {
        final ClientSubLevelContainer container = SubLevelContainer.getContainer(this.level);

        if (container != null && container.inBounds(x, z)) {
            final ClientSubLevel subLevel = (ClientSubLevel) Sable.HELPER.getContaining(this.level, new ChunkPos(x, z));

            if (subLevel != null) {
                subLevel.getRenderData().setDirty(x, y, z, playerChanged);
            }
        }
    }

    @Inject(method = "drawChunkLayer", at = @At("TAIL"))
    public void sable$drawRenderSources(final ChunkSectionLayerGroup group, final ChunkRenderMatrices matrices,
            final double camX, final double camY, final double camZ, final GpuSampler sampler, final CallbackInfo ci) {
        dev.ryanhcode.sable.port.SableTerrainPass.render(group, new Matrix4f(matrices.modelView()),
                new Matrix4f(matrices.projection()), camX, camY, camZ);
    }
}
