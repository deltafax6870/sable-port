package dev.ryanhcode.sable.mixin.dynamic_directional_shading;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicShadingContext;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.CardinalLighting;
import net.neoforged.neoforge.client.model.ao.EnhancedBlockModelLighter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sub-level variant of {@link BlockModelLighterMixin} for NeoForge's enhanced lighter, which is
 * what {@code ModelBlockRenderer} actually uses on NeoForge ({@code ModelBlockRenderer} constructs
 * it via {@code EnhancedBlockModelLighter#newInstance()}).
 */
@Mixin(EnhancedBlockModelLighter.class)
public class EnhancedBlockModelLighterMixin {

    private static final CardinalLighting sable$neutralLighting = new CardinalLighting(1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F);

    @WrapOperation(method = "prepareQuadFlat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockAndTintGetter;cardinalLighting()Lnet/minecraft/world/level/CardinalLighting;"))
    private CardinalLighting sable$flatCardinalLighting(final BlockAndTintGetter instance, final Operation<CardinalLighting> original) {
        if (SableDynamicDirectionalShading.isEnabled() && SableDynamicShadingContext.isOnSubLevel()) {
            return sable$neutralLighting;
        }

        return original.call(instance);
    }
}
