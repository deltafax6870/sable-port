package dev.ryanhcode.sable.mixinhelpers.loaded_chunk_debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.mixinterface.loaded_chunk_debug.DebugChunkProviderAttachments;
import dev.ryanhcode.sable.mixinterface.loaded_chunk_debug.DebugLevelChunkExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.ApiStatus;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

@ApiStatus.Internal
public class SableChunkDebugRenderer {

    public static void render(final PoseStack poseStack, final MultiBufferSource bufferSource, final double camX, final double camY, final double camZ) {
        final long time = System.currentTimeMillis();

        final Minecraft minecraft = Minecraft.getInstance();
        final Entity entity = minecraft.gameRenderer.getMainCamera().entity();
        final VertexConsumer builder = bufferSource.getBuffer(RenderTypes.lines());
        final float lineWidth = minecraft.gameRenderer.getGameRenderState().windowRenderState.appropriateLineWidth;
        final Matrix4f pose = poseStack.last().pose();

        final ClientLevel level = minecraft.level;
        final int minBuildHeight = level.getMinY();
        final int maxBuildHeight = level.getMaxY() + 1;

        final DebugChunkProviderAttachments attachments = (DebugChunkProviderAttachments) level.getChunkSource();
        for (final LevelChunk chunk : attachments.sable$loadedChunks()) {
            final ChunkPos pos = chunk.getPos();
            final float diff = Mth.clamp(time - ((DebugLevelChunkExtension) chunk).sable$getLastUpdate(), 0, 1000) / 1000.0F;
            final float red = 1.0F - diff;
            final float blue = 0.0F;

            final float x = (float) (pos.getMinBlockX() - camX);
            final float z = (float) (pos.getMinBlockZ() - camZ);
            float y = (float) (minBuildHeight - camY);
            if (camY > minBuildHeight) {
                y += (10 * ((1 - diff) / 100));
            } else {
                y -= (10 * ((1 - diff) / 100));
            }
            float y1 = (float) (maxBuildHeight - camY);
            if (camY < maxBuildHeight) {
                y1 -= (10 * ((1 - diff) / 100));
            } else {
                y1 += (10 * ((1 - diff) / 100));
            }

            // Bottom square outline (was a line strip; now one segment per edge)
            sable$segment(builder, pose, lineWidth, x, y, z, x + 16, y, z, x + 16, y, z, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x + 16, y, z, x + 16, y, z + 16, 0, 0, 1, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x + 16, y, z + 16, x, y, z + 16, -1, 0, 0, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x, y, z + 16, x, y, z, 0, 0, -1, red, diff, blue);

            // Top square outline
            sable$segment(builder, pose, lineWidth, x, y1, z, x + 16, y1, z, 1, 0, 0, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x + 16, y1, z, x + 16, y1, z + 16, 0, 0, 1, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x + 16, y1, z + 16, x, y1, z + 16, -1, 0, 0, red, diff, blue);
            sable$segment(builder, pose, lineWidth, x, y1, z + 16, x, y1, z, 0, 0, -1, red, diff, blue);
        }

        final ChunkPos ckPos = entity.chunkPosition();
        final float x = (float) (ckPos.x() * 16 - camX);
        float y = (float) (minBuildHeight - camY);
        float y1 = (float) (maxBuildHeight - camY);
        final float z = (float) (ckPos.z() * 16 - camZ);

        // Vertical legs at the corners of the camera entity's chunk
        for (int xO = 0; xO < 2; xO++) {
            for (int zO = 0; zO < 2; zO++) {
                sable$segment(builder, pose, lineWidth, x + xO * 16, y, z + zO * 16, x + xO * 16, y1, z + zO * 16, 0, 1, 0, 1, 1, 0);
            }
        }

        y = minBuildHeight;
        y = ((int) (y / 16)) * 16;
        y1 = maxBuildHeight;

        // Horizontal rings along the camera entity's chunk column
        for (int yO = (int) y; yO <= y1 + 1; yO += 16) {
            final float levelY = (float) (yO - camY);
            sable$segment(builder, pose, lineWidth, x, levelY, z, x + 16, levelY, z, 1, 0, 0, 0, 0, 1);
            sable$segment(builder, pose, lineWidth, x + 16, levelY, z, x + 16, levelY, z + 16, 0, 0, 1, 0, 0, 1);
            sable$segment(builder, pose, lineWidth, x + 16, levelY, z + 16, x, levelY, z + 16, -1, 0, 0, 0, 0, 1);
            sable$segment(builder, pose, lineWidth, x, levelY, z + 16, x, levelY, z, 0, 0, -1, 0, 0, 1);
        }
    }

    /**
     * Emits a colored line segment for the {@code lines} render type ("debugLineStrip" was removed in the 26.1.2 renderer).
     */
    private static void sable$segment(
        final VertexConsumer builder, final Matrix4fc pose, final float lineWidth,
        final float x1, final float y1, final float z1, final float x2, final float y2, final float z2,
        final float nx, final float ny, final float nz,
        final float red, final float green, final float blue
    ) {
        final Vector3f normal = new Vector3f(nx, ny, nz).normalize();
        builder.addVertex(pose, x1, y1, z1).setColor(red, green, blue, 1.0F).setNormal(normal.x(), normal.y(), normal.z()).setLineWidth(lineWidth);
        builder.addVertex(pose, x2, y2, z2).setColor(red, green, blue, 1.0F).setNormal(normal.x(), normal.y(), normal.z()).setLineWidth(lineWidth);
    }
}