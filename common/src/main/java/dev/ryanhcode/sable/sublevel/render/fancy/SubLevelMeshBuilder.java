package dev.ryanhcode.sable.sublevel.render.fancy;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelTextureCache;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import dev.ryanhcode.sable.port.SableBlockModels;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.chunk.VisibilitySet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3ic;
import org.lwjgl.system.NativeResource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SubLevelMeshBuilder {

    private static final Direction[] DIRECTIONS = Direction.values();

    private final BlockStateModelSet blockRenderer;
    private final BlockEntityRenderDispatcher blockEntityRenderer;
    private final SubLevelTextureCache textureCache;

    public SubLevelMeshBuilder(
            final BlockStateModelSet blockRenderDispatcher,
            final BlockEntityRenderDispatcher blockEntityRenderDispatcher,
            final SubLevelTextureCache textureCache) {
        this.blockRenderer = blockRenderDispatcher;
        this.blockEntityRenderer = blockEntityRenderDispatcher;
        this.textureCache = textureCache;
    }

    public Results compile(final Vector3ic origin, final SectionPos sectionPos, final RenderSectionRegion renderChunkRegion, final SectionBufferBuilderPack sectionBufferBuilderPack) {
        final Results results = new Results();
        final BlockPos min = sectionPos.origin();
        final BlockPos max = min.offset(15, 15, 15);
        final VisGraph visGraph = new VisGraph();
        final PoseStack poseStack = new PoseStack();
        final Map<RenderType, QuadMesh> faceMeshes = new Reference2ObjectArrayMap<>(ChunkSectionLayer.values().length);
        final RandomSource randomSource = RandomSource.create();
        final BlockPos.MutableBlockPos offsetPos = new BlockPos.MutableBlockPos();
        final BlockPos.MutableBlockPos rightPos = new BlockPos.MutableBlockPos();
        final BlockPos.MutableBlockPos upPos = new BlockPos.MutableBlockPos();
        final BlockPos.MutableBlockPos forwardPos = new BlockPos.MutableBlockPos();
        final BlockPos.MutableBlockPos aoOffsetPos = new BlockPos.MutableBlockPos();

        for (final BlockPos pos : BlockPos.betweenClosed(min, max)) {
            final BlockState blockState = renderChunkRegion.getBlockState(pos);
            if (blockState.isSolidRender()) {
                visGraph.setOpaque(pos);
            }

            if (blockState.hasBlockEntity()) {
                final BlockEntity blockEntity = renderChunkRegion.getBlockEntity(pos);
                if (blockEntity != null) {
                    this.handleBlockEntity(results, blockEntity);
                }
            }

            // TODO
//            final FluidState fluidState = blockState.getFluidState();
//            if (!fluidState.isEmpty()) {
//                final RenderType renderType = ItemBlockRenderTypes.getRenderLayer(fluidState);
//                final BufferBuilder bufferBuilder = this.getOrBeginLayer(map, sectionBufferBuilderPack, renderType);
//                this.blockRenderer.renderLiquid(blockPos3, renderChunkRegion, bufferBuilder, blockState, fluidState);
//            }

            if (blockState.getRenderShape() == RenderShape.MODEL) {
                final BlockStateModel model = this.blockRenderer.get(blockState);
                final long seed = blockState.getSeed(pos);

                randomSource.setSeed(seed);
                final List<BakedQuad> unculledQuads = SableBlockModels.quads(model, renderChunkRegion, pos, blockState, randomSource, null);
                if (unculledQuads.isEmpty()) {
                    @SuppressWarnings("unchecked")
                    final List<BakedQuad>[] quads = (List<BakedQuad>[]) new List<?>[6];
                    boolean valid = true;

                    for (final Direction direction : DIRECTIONS) {
                        randomSource.setSeed(seed);
                        final List<BakedQuad> culledQuads = SableBlockModels.quads(model, renderChunkRegion, pos, blockState, randomSource, direction);
                        if (culledQuads.isEmpty()) { valid = false; break; }
                        for (int index = 0; index < culledQuads.size(); index++) {
                            final BakedQuad quad = culledQuads.get(index);
                            if (!isAxisAligned(quad)) { valid = false; break; }
                            for (int previous = 0; previous < index; previous++) {
                                if (SableBlockModels.renderType(quad) == SableBlockModels.renderType(culledQuads.get(previous))) {
                                    valid = false; break;
                                }
                            }
                            if (!valid) break;
                        }
                        if (!valid) break;
                        // quads() returns a fresh compile-local list; retain it without another allocation.
                        quads[direction.get3DDataValue()] = culledQuads;
                    }

                    if (valid) {
                        final int posX = pos.getX() & 15;
                        final int posY = pos.getY() & 15;
                        final int posZ = pos.getZ() & 15;

                        for (final Direction direction : DIRECTIONS) {
                            offsetPos.setWithOffset(pos, direction);
                            if (Block.shouldRenderFace(renderChunkRegion, pos, blockState, renderChunkRegion.getBlockState(offsetPos), direction)) {
                                final int packedLight = LevelRenderer.getLightCoords(LevelRenderer.BrightnessGetter.DEFAULT, renderChunkRegion, blockState, offsetPos);
                                final int packedBase = posX | posY << 4 | posZ << 8
                                        | net.minecraft.util.LightCoordsUtil.sky(packedLight) << 12
                                        | net.minecraft.util.LightCoordsUtil.block(packedLight) << 16;
                                final int sectionData = (sectionPos.x() - origin.x()) | ((sectionPos.y() - origin.y()) << 8)
                                        | ((sectionPos.z() - origin.z()) << 16)
                                        | getFaceAO(renderChunkRegion, offsetPos, direction, aoOffsetPos, rightPos, upPos, forwardPos);
                                for (var quad : quads[direction.get3DDataValue()]) {
                                    final RenderType renderType = SableBlockModels.renderType(quad);
                                    final QuadMesh mesh = faceMeshes.computeIfAbsent(renderType, unused -> new QuadMesh());
                                    final int textureId = this.textureCache.getTextureId(quad);
                                    final IntList face = mesh.faces[direction.get3DDataValue()];
                                    face.add(packedBase | textureId << 20);
                                    face.add(sectionData);
                                }
                            }
                        }
                        continue;
                    }
                }

                System.out.printf("Block at %s isn't a cube %n", pos);
                // TODO
//                poseStack.pushPose();
//                poseStack.translate((float) SectionPos.sectionRelative(pos.getX()), (float) SectionPos.sectionRelative(pos.getY()), (float) SectionPos.sectionRelative(pos.getZ()));
//                this.blockRenderer.renderBatched(blockState, pos, renderChunkRegion, poseStack, bufferBuilder, true, randomSource);
//                poseStack.popPose();
            }
        }

        results.renderedQuadLayers.putAll(faceMeshes);

        results.visibilitySet = visGraph.resolve();
        return results;
    }

    private static int getFaceAO(final BlockAndTintGetter level, final BlockPos pos, final Direction direction, final BlockPos.MutableBlockPos offset, final BlockPos.MutableBlockPos right, final BlockPos.MutableBlockPos up, final BlockPos.MutableBlockPos forward) {
        if (!Minecraft.getInstance().options.ambientOcclusion().get()) {
            return 0;
        }

        switch (direction) {
            case DOWN -> {
                right.set(0, 0, -1);
                up.set(1, 0, 0);
            }
            case UP -> {
                right.set(0, 0, 1);
                up.set(1, 0, 0);
            }
            case NORTH -> {
                right.set(-1, 0, 0);
                up.set(0, 1, 0);
            }
            case SOUTH -> {
                right.set(1, 0, 0);
                up.set(0, 1, 0);
            }
            case WEST -> {
                right.set(0, 0, 1);
                up.set(0, 1, 0);
            }
            case EAST -> {
                right.set(0, 0, -1);
                up.set(0, 1, 0);
            }
        }

        offset.setWithOffset(pos, -up.getX(), -up.getY(), -up.getZ());
        final boolean downAO = isOpaque(level, offset);
        final boolean downLeftAO = isOpaque(level, offset.move(-right.getX(), -right.getY(), -right.getZ()));
        final boolean leftAO = isOpaque(level, offset.move(up.getX(), up.getY(), up.getZ()));
        final boolean upLeftAO = isOpaque(level, offset.move(up.getX(), up.getY(), up.getZ()));
        final boolean upAO = isOpaque(level, offset.move(right.getX(), right.getY(), right.getZ()));
        final boolean upRightAO = isOpaque(level, offset.move(right.getX(), right.getY(), right.getZ()));
        final boolean rightAO = isOpaque(level, offset.move(-up.getX(), -up.getY(), -up.getZ()));
        final boolean downRightAO = isOpaque(level, offset.move(-up.getX(), -up.getY(), -up.getZ()));

        final int ao0 = vertexAO(downAO, leftAO, downLeftAO);
        final int ao1 = vertexAO(downAO, rightAO, downRightAO);
        final int ao2 = vertexAO(upAO, rightAO, upRightAO);
        final int ao3 = vertexAO(upAO, leftAO, upLeftAO);

        return switch (direction) {
            case NORTH, SOUTH, WEST, EAST -> ao3 << 24 | ao0 << 26 | ao1 << 28 | ao2 << 30;
            default -> ao0 << 24 | ao1 << 26 | ao2 << 28 | ao3 << 30;
        };
    }

    private static int vertexAO(final boolean side1, final boolean side2, final boolean corner) {
        if (side1 && side2) {
            return 3;
        }

        return (side1 ? 1 : 0) + (side2 ? 1 : 0) + (corner ? 1 : 0);
    }

    private static boolean isOpaque(final BlockAndTintGetter level, final BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }

    private static boolean isAxisAligned(final BakedQuad quad) {
        return SableBlockModels.isAxisAligned(quad);
    }

    private ByteBufferBuilder getOrBeginQuadLayer(final Map<ChunkSectionLayer, ByteBufferBuilder> map, final SectionBufferBuilderPack pack, final ChunkSectionLayer renderType) {
        ByteBufferBuilder bufferBuilder = map.get(renderType);
        if (bufferBuilder == null) {
            bufferBuilder = pack.buffer(renderType);
            map.put(renderType, bufferBuilder);
        }

        return bufferBuilder;
    }

    private <E extends BlockEntity> void handleBlockEntity(final Results results, final E blockEntity) {
        final BlockEntityRenderer<E, ?> blockEntityRenderer = this.blockEntityRenderer.getRenderer(blockEntity);
        if (blockEntityRenderer != null) {
            if (blockEntityRenderer.shouldRenderOffScreen()) {
                results.globalBlockEntities.add(blockEntity);
            } else {
                results.blockEntities.add(blockEntity);
            }
        }
    }

    public static class QuadMesh {

        private final IntList[] faces;

        public QuadMesh() {
            this.faces = new IntArrayList[DIRECTIONS.length];
            for (int i = 0; i < this.faces.length; i++) {
                this.faces[i] = new IntArrayList();
            }
        }

        public IntList[] getFaces() {
            return this.faces;
        }
    }

    public static final class Results implements NativeResource {
        public final List<BlockEntity> globalBlockEntities = new ArrayList<>();
        public final List<BlockEntity> blockEntities = new ArrayList<>();
        public final Map<RenderType, QuadMesh> renderedQuadLayers = new Reference2ObjectArrayMap<>();
        public final Map<RenderType, MeshData> renderedModelLayers = new Reference2ObjectArrayMap<>();
        public VisibilitySet visibilitySet = new VisibilitySet();
        @Nullable
        public MeshData.SortState transparencyState;

        @Override
        public void free() {
            this.renderedModelLayers.values().forEach(MeshData::close);
        }
    }
}
