package dev.ryanhcode.sable.neoforge.mixin.compatibility.flywheel;

import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractBlockEntityVisual.class)
public class AbstractBlockEntityVisualMixin {

    @Redirect(method = "relight(Lnet/minecraft/core/BlockPos;[Ldev/engine_room/flywheel/lib/instance/FlatLit;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightCoords(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int sable$getLightColor(final BlockAndLightGetter blockAndTintGetter, final BlockPos blockPos) {
        final ClientSubLevelContainer container = SubLevelContainer.getContainer(Minecraft.getInstance().level);
        assert container != null;
        final SubLevel subLevel = Sable.HELPER.getContainingClient(blockPos);

        if (subLevel instanceof final ClientSubLevel clientSubLevel) {
            final int color = LevelRenderer.getLightCoords(blockAndTintGetter, blockPos);
            return clientSubLevel.scaleLightColor(color);
        }

        return LevelRenderer.getLightCoords(blockAndTintGetter, blockPos);
    }
}
