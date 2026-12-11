package dev.ryanhcode.sable.mixin.dynamic_directional_shading;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicShadingContext;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.world.level.CardinalLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Upstream wrapped {@code BlockAndTintGetter#getShade(Direction, boolean)} in the block face
 * rendering to neutralize axis-aligned directional shading while compiling sub-level sections,
 * because the dynamic directional shading shader applies the sub-level's own rotated shading.
 * The 26.1.2 renderer computes the directional component from {@link CardinalLighting}, so the
 * level's cardinal lighting is replaced with an all-1.0 variant while the flag is set.
 * <p>
 * This targets the vanilla lighter; {@code ModelBlockRenderer} uses NeoForge's
 * {@code EnhancedBlockModelLighter} by default (see {@link EnhancedBlockModelLighterMixin}).
 */
@Mixin(BlockModelLighter.class)
public class BlockModelLighterMixin {

    private static final CardinalLighting sable$neutralLighting = new CardinalLighting(1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F);

    @WrapOperation(method = "prepareQuadFlat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;cardinalLighting()Lnet/minecraft/world/level/CardinalLighting;"))
    private CardinalLighting sable$flatCardinalLighting(final BlockAndTintGetter instance, final Operation<CardinalLighting> original) {
        if (SableDynamicDirectionalShading.isEnabled() && SableDynamicShadingContext.isOnSubLevel()) {
            return sable$neutralLighting;
        }

        return original.call(instance);
    }

    @WrapOperation(method = "prepareQuadAmbientOcclusion", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;cardinalLighting()Lnet/minecraft/world/level/CardinalLighting;"))
    private CardinalLighting sable$ambientOcclusionCardinalLighting(final BlockAndTintGetter instance, final Operation<CardinalLighting> original) {
        if (SableDynamicDirectionalShading.isEnabled() && SableDynamicShadingContext.isOnSubLevel()) {
            return sable$neutralLighting;
        }

        return original.call(instance);
    }
}
