package dev.ryanhcode.sable.neoforge.mixin.dynamic_directional_shading;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicShadingContext;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(SectionCompiler.class)
public class SectionCompilerMixin {

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;", at = @At(value = "HEAD"))
    private void sable$preCompile(final SectionPos sectionPos, final RenderSectionRegion region, final VertexSorting sorting, final SectionBufferBuilderPack pack, final List<AddSectionGeometryEvent.AdditionalSectionRenderer> list, final CallbackInfoReturnable<SectionCompiler.Results> cir) {
        final ClientLevel level = Minecraft.getInstance().level;
        final SubLevelContainer container = SubLevelContainer.getContainer(level);

        final LevelPlot plot = container.getPlot(sectionPos.chunk());

        SableDynamicShadingContext.setOnSubLevel(plot != null);
    }

    @Inject(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;", at = @At("TAIL"))
    private void sable$postCompile(final SectionPos arg, final RenderSectionRegion arg2, final VertexSorting arg3, final SectionBufferBuilderPack arg4, final List<AddSectionGeometryEvent.AdditionalSectionRenderer> additionalRenderers, final CallbackInfoReturnable<SectionCompiler.Results> cir) {
        SableDynamicShadingContext.setOnSubLevel(false);
    }

    /**
     * Upstream wrapped the quad consumer in {@link dev.ryanhcode.sable.render.dynamic_shade.SubLevelVertexConsumer} inside
     * {@code ModelBlockRenderer#putQuadData} to make shade-less quads emit a straight-up normal so the dynamic
     * directional shading shader can shade them per sub-level rotation. In the 26.1.2 renderer the section quads are
     * emitted through {@code BufferBuilder#putBlockBakedQuad} from the {@code BlockQuadOutput} lambdas, so the same
     * substitution happens here when the compile is a sub-level section.
     */
    @WrapOperation(method = {"lambda$compile$0", "lambda$compile$1"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;putBlockBakedQuad(FFFLnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"))
    private void sable$putBlockBakedQuad(final BufferBuilder builder, final float x, final float y, final float z, final BakedQuad quad, final QuadInstance instance, final Operation<Void> original) {
        if (!SableDynamicDirectionalShading.isEnabled() || !SableDynamicShadingContext.isOnSubLevel() || quad.materialInfo().shade()) {
            original.call(builder, x, y, z, quad, instance);
            return;
        }

        // Vanilla putBlockBakedQuad with the normal forced straight up
        final int lightEmission = quad.materialInfo().lightEmission();
        for (int vertex = 0; vertex < 4; vertex++) {
            final Vector3fc position = quad.position(vertex);
            final long packedUv = quad.packedUV(vertex);
            final int vertexColor = ARGB.multiply(instance.getColor(vertex), quad.bakedColors().color(vertex));
            final int light = instance.getLightCoordsWithEmission(vertex, lightEmission);
            final float u = UVPair.unpackU(packedUv);
            final float v = UVPair.unpackV(packedUv);
            builder.addVertex(position.x() + x, position.y() + y, position.z() + z, vertexColor, u, v, instance.overlayCoords(), light, 0.0F, 1.0F, 0.0F);
        }
    }

}
