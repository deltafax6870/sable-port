package dev.ryanhcode.sable.mixinhelpers.sublevel_render.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.port.ExtractedPoses;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.SortedSet;

/** Extracts native states while the world is readable; submission uses immutable pose copies. */
public class VanillaSubLevelBlockEntityRenderer implements SubLevelRenderDispatcher.BlockEntityRenderer {
    private final BlockEntityRenderDispatcher dispatcher;
    private final Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress;
    private final ExtractedPoses<BlockEntityRenderState> poses = new ExtractedPoses<>();
    private final Set<BlockEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private LevelRenderState output;
    private boolean showOutlines;

    public VanillaSubLevelBlockEntityRenderer(BlockEntityRenderDispatcher dispatcher,
            Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress) {
        this.dispatcher = dispatcher;
        this.destructionProgress = destructionProgress;
    }

    public void beginFrame(LevelRenderState output, boolean showOutlines) {
        poses.clear();
        seen.clear();
        this.output = output;
        this.showOutlines = showOutlines;
    }

    public void endFrame() { output = null; seen.clear(); }

    public void submit(BlockEntityRenderState state, PoseStack stack, Runnable draw) {
        poses.submit(state, stack, draw);
    }

    @Override
    public BlockEntityRenderDispatcher getBlockEntityRenderDispatcher() { return dispatcher; }

    @Override
    public void renderSingleBE(BlockEntity entity, PoseStack stack, float partialTick,
            double cameraX, double cameraY, double cameraZ) {
        if (output == null) throw new IllegalStateException("Block entity extraction requires an active frame");
        if (entity.isRemoved() || !seen.add(entity)) return;
        BlockPos pos = entity.getBlockPos();
        stack.pushPose();
        try {
            stack.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
            ModelFeatureRenderer.CrumblingOverlay overlay = null;
            SortedSet<BlockDestructionProgress> progresses = destructionProgress.get(pos.asLong());
            if (progresses != null && !progresses.isEmpty()) {
                int progress = progresses.last().getProgress();
                if (progress >= 0 && progress < 10) {
                    overlay = new ModelFeatureRenderer.CrumblingOverlay(progress, stack.last().copy());
                }
            }
            BlockEntityRenderState state = dispatcher.tryExtractRenderState(entity, partialTick, overlay, null);
            if (state != null) {
                poses.put(state, stack.last());
                output.blockEntityRenderStates.add(state);
                var player = net.minecraft.client.Minecraft.getInstance().player;
                if (showOutlines && player != null && entity.hasCustomOutlineRendering(player)) output.haveGlowingEntities = true;
            }
        } finally {
            stack.popPose();
        }
    }
}
