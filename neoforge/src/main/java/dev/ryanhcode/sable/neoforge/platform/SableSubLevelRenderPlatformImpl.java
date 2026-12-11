package dev.ryanhcode.sable.neoforge.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.neoforge.compatibility.flywheel.FlywheelCompatNeoForge;
import dev.ryanhcode.sable.platform.SableSubLevelRenderPlatform;
import dev.ryanhcode.sable.sublevel.render.vanilla.SingleBlockSubLevelWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@ApiStatus.Internal
public class SableSubLevelRenderPlatformImpl implements SableSubLevelRenderPlatform {
    private final ThreadLocal<net.minecraft.client.renderer.block.ModelBlockRenderer> modelRenderer = ThreadLocal.withInitial(
            () -> new net.minecraft.client.renderer.block.ModelBlockRenderer(false, true, Minecraft.getInstance().getBlockColors()));

    @SuppressWarnings("DataFlowIssue")
    @Override
    public void tesselateBlock(final SingleBlockSubLevelWrapper blockAndTintGetter, final BlockStateModel bakedModel, final BlockState blockState, final BlockPos pos, final PoseStack poseStack, final VertexConsumer vertexConsumer, final RandomSource randomSource, final long seed, final int packedOverlay, final @Nullable RenderType renderType) {
        final VertexConsumer consumer = dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading.isEnabled()
                && dev.ryanhcode.sable.render.dynamic_shade.SableDynamicShadingContext.isOnSubLevel()
                ? new dev.ryanhcode.sable.render.dynamic_shade.SubLevelVertexConsumer(vertexConsumer)
                : vertexConsumer;
        dev.ryanhcode.sable.port.SableBlockModels.tesselate(this.modelRenderer.get(), blockAndTintGetter, bakedModel, blockState, pos, poseStack, consumer, seed, packedOverlay, renderType);
    }

    @Override
    public List<RenderType> getRenderLayers(final SingleBlockSubLevelWrapper blockAndTintGetter, final BlockStateModel bakedModel, final BlockState blockState, final BlockPos pos, final RandomSource randomSource) {
        return dev.ryanhcode.sable.port.SableBlockModels.layers(bakedModel, blockAndTintGetter, pos, blockState, randomSource);
    }

    @Override
    public void tryAddFlywheelVisual(final BlockEntity blockEntity) {
        if (FlywheelCompatNeoForge.FLYWHEEL_LOADED) {
            FlywheelCompatNeoForge.tryAddVisual(blockEntity);
        }
    }
}
