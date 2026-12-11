package dev.ryanhcode.sable.sublevel.render.dispatcher;

import foundry.veil.api.client.render.shader.uniform.UniformView;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.index.SableTags;
import dev.ryanhcode.sable.mixinterface.BlockEntityRenderDispatcherExtension;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicShadingContext;
import dev.ryanhcode.sable.render.sky_light_shadow.SableDynamicSkyLightShadowPreProcessor;
import dev.ryanhcode.sable.render.sky_light_shadow.SableSkyLightShadows;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaSingleSubLevelRenderData;
import foundry.veil.api.client.render.CullFrustum;
import foundry.veil.api.client.render.MatrixStack;
import foundry.veil.api.client.render.VeilRenderBridge;
import foundry.veil.api.client.render.profiler.RenderProfilerCounter;
import foundry.veil.api.client.render.profiler.VeilRenderProfiler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.renderer.rendertype.RenderType;
import dev.ryanhcode.sable.port.SableNativeProgram;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.SequencedSet;
import java.util.function.Consumer;

public class VanillaSubLevelRenderDispatcher implements SubLevelRenderDispatcher {

    private final SequencedSet<RenderType> singleBlockLayers;

    public VanillaSubLevelRenderDispatcher() {
        this.singleBlockLayers = new LinkedHashSet<>();
    }

    public static void setupDynamicEffects(final SableNativeProgram shader, final boolean onSubLevel, final boolean upload) {
        var inverse = shader.getUniform("SableViewInverse");
        if (inverse != null) inverse.set(new org.joml.Matrix3f(Minecraft.getInstance().gameRenderer.getMainCamera().getViewRotationMatrix(new Matrix4f())).invert());
        final UniformView sableEnableNormalLighting = shader.getUniform("SableEnableNormalLighting");
        final UniformView sableEnableSkyLightShadows = shader.getUniform(SableDynamicSkyLightShadowPreProcessor.ENABLE_UNIFORM);

        if (sableEnableNormalLighting != null) {
            sableEnableNormalLighting.set(onSubLevel ? 1.0F : 0.0F);
            if (upload) {
                sableEnableNormalLighting.upload();
            }
        }

        if (sableEnableSkyLightShadows != null) {
            sableEnableSkyLightShadows.set(onSubLevel || !SableSkyLightShadows.isEnabled() ? 0.0F : 1.0F);
            if (upload) {
                sableEnableSkyLightShadows.upload();
            }
        }

        final UniformView sableSkyLightScale = shader.getUniform("SableSkyLightScale");

        if (sableSkyLightScale != null) {
            sableSkyLightScale.set(1.0f);
            if (upload) {
                sableSkyLightScale.upload();
            }
        }
    }

    /**
     * Checks if this sub-level is a single block, and therefore can use simpler batched rendering
     */
    public static boolean isSingleBlock(final ClientSubLevel subLevel) {
        final BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        final boolean isSingle = bounds != null && bounds.minX() == bounds.maxX() && bounds.minY() == bounds.maxY() && bounds.minZ() == bounds.maxZ();
        if (!isSingle) {
            return false;
        }

        final BlockState blockState = subLevel.getLevel().getBlockState(new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ()));
        return !blockState.is(SableTags.ALWAYS_CHUNK_RENDERING);
    }

    @Override
    public void onResourceManagerReload(@NotNull final ResourceManager resourceManager) {
    }

    @Override
    public SubLevelRenderData resize(final ClientSubLevel subLevel, final SubLevelRenderData renderData) {
        if (renderData instanceof VanillaSingleSubLevelRenderData ^ isSingleBlock(subLevel)) {
            renderData.close();

            // Force-rebuild the data
            final SubLevelRenderData data = this.createRenderData(subLevel);
            if (data instanceof VanillaChunkedSubLevelRenderData) {
                data.compileSections(PrioritizeChunkUpdates.NEARBY, new RenderRegionCache(), Minecraft.getInstance().gameRenderer.getMainCamera());
            }

            return data;
        }

        if (renderData instanceof final VanillaChunkedSubLevelRenderData chunkedRenderData) {
            chunkedRenderData.resize();
            chunkedRenderData.compileSections(PrioritizeChunkUpdates.NEARBY, new RenderRegionCache(), Minecraft.getInstance().gameRenderer.getMainCamera());
        }
        return renderData;
    }

    @Override
    public SubLevelRenderData createRenderData(final ClientSubLevel subLevel) {
        if (isSingleBlock(subLevel)) {
            return new VanillaSingleSubLevelRenderData(subLevel);
        }

        final SectionRenderDispatcher sectionRenderDispatcher = Minecraft.getInstance().levelRenderer.getSectionRenderDispatcher();
        return new VanillaChunkedSubLevelRenderData(subLevel, sectionRenderDispatcher);
    }

    @Override
    public void updateCulling(final Iterable<ClientSubLevel> sublevels, final double cameraX, final double cameraY, final double cameraZ, final CullFrustum cullFrustum, final boolean isSpectator) {
        // TODO
    }

    @Override
    public void renderSectionLayer(final Iterable<ClientSubLevel> sublevels, final RenderType renderType, final SableNativeProgram shader, final double cameraX, final double cameraY, final double cameraZ, final Matrix4f modelView, final Matrix4f projection, final float partialTicks) {
        VanillaSubLevelRenderDispatcher.setupDynamicEffects(shader, true, true);

        final VeilRenderProfiler profiler = VeilRenderProfiler.get();
        profiler.push("sublevel_render", RenderProfilerCounter.STANDARD_GEOMETRY);
        for (final ClientSubLevel sublevel : sublevels) {
            final SubLevelRenderData data = sublevel.getRenderData();

            // We'll render the single block sub-levels in a pass afterward
            if (!(data instanceof final VanillaChunkedSubLevelRenderData chunkedRenderData)) {
                this.singleBlockLayers.addLast(renderType);
                continue;
            }

            chunkedRenderData.renderChunkedSubLevel(renderType, shader, modelView, cameraX, cameraY, cameraZ);
        }
        profiler.pop();

        VanillaSubLevelRenderDispatcher.setupDynamicEffects(shader, false, false);
    }

    @Override
    public void renderAfterSections(final Iterable<ClientSubLevel> sublevels, final double cameraX, final double cameraY, final double cameraZ, final Matrix4f modelView, final Matrix4f projection, final float partialTicks) {
        if (this.singleBlockLayers.isEmpty()) {
            return;
        }

        SableDynamicShadingContext.setOnSubLevel(true);

        final VeilRenderProfiler profiler = VeilRenderProfiler.get();
        profiler.push("sublevel_render_single", RenderProfilerCounter.STANDARD_GEOMETRY);
        for (final RenderType layer : this.singleBlockLayers) {
            final BufferBuilder consumer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);

            for (final ClientSubLevel sublevel : sublevels) {
                final SubLevelRenderData data = sublevel.getRenderData();

                if (!(data instanceof final VanillaSingleSubLevelRenderData singleRenderData)) {
                    continue;
                }

                singleRenderData.renderSingleBlock(layer, consumer, modelView, cameraX, cameraY, cameraZ);
            }

            final MeshData meshData = consumer.build();
            if (meshData != null) {
                try (var shader = SableNativeProgram.of(layer)) {
                    setupDynamicEffects(shader, true, true);
                    var matrices = RenderSystem.getModelViewStack();
                    matrices.pushMatrix();
                    try {
                        matrices.set(modelView);
                        layer.draw(meshData);
                    } finally {
                        matrices.popMatrix();
                        setupDynamicEffects(shader, false, false);
                    }
                }
            }
        }
        profiler.pop();

        SableDynamicShadingContext.setOnSubLevel(false);

        this.singleBlockLayers.clear();
    }

    @Override
    public void renderBlockEntities(final Iterable<ClientSubLevel> sublevels, final BlockEntityRenderer blockEntityRenderer, final double cameraX, final double cameraY, final double cameraZ, final float partialTick) {
        dev.ryanhcode.sable.port.SableBlockEntityExtraction.extract(sublevels, blockEntityRenderer,
                cameraX, cameraY, cameraZ, partialTick);
    }

    @Override
    public void addDebugInfo(final Consumer<String> consumer) {
    }

    @Override
    public void free() {
    }
}
