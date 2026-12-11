package dev.ryanhcode.sable.sublevel.render.dispatcher;

import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaSingleSubLevelRenderData;
import net.minecraft.util.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;

public class ReachAroundSubLevelRenderDispatcher extends VanillaSubLevelRenderDispatcher {

    private SectionBufferBuilderPool sectionBufferPool;
    private SectionRenderDispatcher sectionRenderDispatcher;

    public ReachAroundSubLevelRenderDispatcher() {

    }

    private SectionRenderDispatcher getSectionRenderDispatcher(final LevelRenderer levelRenderer, final ClientLevel level) {
        if (this.sectionRenderDispatcher == null) {
            final Minecraft minecraft = Minecraft.getInstance();
            final RenderBuffers renderBuffers = minecraft.renderBuffers();

            this.sectionBufferPool = SectionBufferBuilderPool.allocate(Math.max(1, Runtime.getRuntime().availableProcessors() / 4));
            ((dev.ryanhcode.sable.port.ManagedSectionBufferPool)this.sectionBufferPool).sable$markOwned();
            try (var budget = dev.ryanhcode.sable.port.SableRenderBudget.open()) {
                this.sectionRenderDispatcher = new SectionRenderDispatcher(
                        level, levelRenderer, Util.backgroundExecutor(), renderBuffers, this.createSectionCompiler(minecraft));
            }

            this.sectionRenderDispatcher.bufferPool = this.sectionBufferPool;
        }

        this.sectionRenderDispatcher.setLevel(level, this.createSectionCompiler(Minecraft.getInstance()));
        return this.sectionRenderDispatcher;
    }

    private SectionCompiler createSectionCompiler(final Minecraft minecraft) {
        return new SectionCompiler(minecraft.options.ambientOcclusion().get(), minecraft.options.cutoutLeaves().get(),
                minecraft.getModelManager().getBlockStateModelSet(), minecraft.getModelManager().getFluidStateModelSet(),
                minecraft.getBlockColors(), minecraft.getBlockEntityRenderDispatcher());
    }

    @Override
    public void rebuild(final Iterable<ClientSubLevel> sublevels) {
        if (this.sectionRenderDispatcher != null) {
            this.sectionRenderDispatcher.clearCompileQueue();
        }

        super.rebuild(sublevels);
    }

    @Override
    public SubLevelRenderData createRenderData(final ClientSubLevel subLevel) {
        if (isSingleBlock(subLevel)) {
            return new VanillaSingleSubLevelRenderData(subLevel);
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final LevelRenderer levelRenderer = minecraft.levelRenderer;
        final SectionRenderDispatcher sectionRenderDispatcher = this.getSectionRenderDispatcher(levelRenderer, subLevel.getLevel());

        return new VanillaChunkedSubLevelRenderData(subLevel, sectionRenderDispatcher);
    }

    @Override
    public void preRenderChunks(final Camera camera) {
        if (this.sectionRenderDispatcher != null) {
            final Minecraft minecraft = Minecraft.getInstance();
            this.sectionRenderDispatcher.setCameraPosition(camera.position());

            net.minecraft.util.profiling.Profiler.get().push("sub_level_upload");
            this.sectionRenderDispatcher.lock();
            try { this.sectionRenderDispatcher.uploadGlobalGeomBuffersToGPU(); }
            finally { this.sectionRenderDispatcher.unlock(); }
            net.minecraft.util.profiling.Profiler.get().pop();
        }
    }

    @Override
    public void free() {
        if (this.sectionRenderDispatcher != null) {
            this.sectionRenderDispatcher.dispose();
            this.sectionRenderDispatcher = null;
            ((dev.ryanhcode.sable.port.ManagedSectionBufferPool)this.sectionBufferPool).sable$closeOwned();
            this.sectionBufferPool = null;
        }

        super.free();
    }
}
