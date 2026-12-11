package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Native multipart model collection and pose-aware quad emission for single-block plots. */
public final class SableBlockModels {
    private SableBlockModels() {}

    public static RenderType renderType(net.minecraft.client.renderer.chunk.ChunkSectionLayer layer) {
        return switch (layer) {
            case SOLID -> net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock();
            case CUTOUT -> net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock();
            case TRANSLUCENT -> net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock();
        };
    }

    public static net.minecraft.client.renderer.chunk.ChunkSectionLayer terrainLayer(RenderType type) {
        for (var layer : net.minecraft.client.renderer.chunk.ChunkSectionLayer.values()) {
            if (renderType(layer) == type) return layer;
        }
        throw new IllegalArgumentException("Not a sublevel terrain render type: " + type);
    }

    public static RenderType renderType(BakedQuad quad) {
        var custom = quad.materialInfo().itemRenderType();
        return SableCustomLayers.contains(custom) ? custom : renderType(quad.materialInfo().layer());
    }

    public static List<RenderType> layers(BlockStateModel model, BlockAndTintGetter level, BlockPos pos,
            BlockState state, RandomSource random) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(level, pos, state, random, parts);
        var layers = new LinkedHashSet<RenderType>();
        for (var part : parts) {
            for (Direction direction : Direction.values()) {
                for (var quad : part.getQuads(direction)) layers.add(renderType(quad));
            }
            for (var quad : part.getQuads(null)) layers.add(renderType(quad));
        }
        return List.copyOf(layers);
    }

    public static List<BakedQuad> quads(BlockStateModel model, BlockAndTintGetter level, BlockPos pos,
            BlockState state, RandomSource random, @Nullable Direction direction) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(level, pos, state, random, parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (var part : parts) quads.addAll(part.getQuads(direction));
        return quads;
    }

    public static boolean isAxisAligned(BakedQuad quad) {
        for (int vertex = 0; vertex < 4; vertex++) {
            var position = quad.position(vertex);
            if (Math.abs(position.x() - Math.round(position.x())) > 1e-2
                    || Math.abs(position.y() - Math.round(position.y())) > 1e-2
                    || Math.abs(position.z() - Math.round(position.z())) > 1e-2) return false;
        }
        return true;
    }

    public static void tesselate(ModelBlockRenderer renderer, BlockAndTintGetter level, BlockStateModel model,
            BlockState state, BlockPos pos, PoseStack pose, VertexConsumer consumer, long seed, int overlay,
            @Nullable RenderType layer) {
        renderer.tesselateBlock((x, y, z, quad, instance) -> emitQuad(pose, consumer, x, y, z, quad, instance, overlay, layer),
                0, 0, 0, level, pos, state, model, seed);
    }

    public static void emitQuad(PoseStack pose, VertexConsumer consumer, float x, float y, float z,
            BakedQuad quad, QuadInstance instance, int overlay, @Nullable RenderType layer) {
        if (layer != null && layer != renderType(quad)) return;
        int previousOverlay = instance.overlayCoords();
        pose.pushPose();
        try {
            pose.translate(x, y, z);
            instance.setOverlayCoords(overlay);
            consumer.putBakedQuad(pose.last(), quad, instance);
        } finally {
            instance.setOverlayCoords(previousOverlay);
            pose.popPose();
        }
    }
}
