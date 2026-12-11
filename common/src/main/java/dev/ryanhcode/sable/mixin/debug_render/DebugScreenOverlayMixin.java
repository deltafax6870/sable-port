package dev.ryanhcode.sable.mixin.debug_render;

import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;extractLines(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Ljava/util/List;Z)V"))
    private void sable$addDebugInfo(DebugScreenOverlay overlay, net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            List<String> value, boolean alignLeft, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
        if (!alignLeft) { original.call(overlay, graphics, value, alignLeft); return; }
        final SubLevelContainer container = SubLevelContainer.getContainer(Minecraft.getInstance().level);

        value.add("");
        value.add(ChatFormatting.UNDERLINE + "Sable");
        if (container instanceof final ClientSubLevelContainer clientContainer) {
            clientContainer.addDebugInfo(value::add);
        }
        SubLevelRenderDispatcher.get().addDebugInfo(value::add);

        original.call(overlay, graphics, value, alignLeft);
    }
}