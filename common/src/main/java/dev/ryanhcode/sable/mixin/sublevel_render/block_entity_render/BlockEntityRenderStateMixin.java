package dev.ryanhcode.sable.mixin.sublevel_render.block_entity_render;

import dev.ryanhcode.sable.Sable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockEntityRenderState.class)
public abstract class BlockEntityRenderStateMixin {
    @Redirect(method = "extractBase", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightCoords(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I"))
    private static int sable$plotLight(net.minecraft.world.level.BlockAndLightGetter level, BlockPos pos) {
        int light = LevelRenderer.getLightCoords(level, pos);
        var sublevel = Sable.HELPER.getContainingClient(pos);
        return sublevel == null ? light : sublevel.scaleLightColor(light);
    }
}
