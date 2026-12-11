package dev.ryanhcode.sable.mixin.sublevel_render;

import dev.ryanhcode.sable.port.SableRenderBudget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;

/** Arena pages may grow by adding pages; retain the original maximum single-upload staging capacities. */
@Mixin(SectionRenderDispatcher.class)
public class SectionArenaBudgetMixin {
    @ModifyArgs(method = "lambda$new$0", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/UberGpuBuffer;<init>(Ljava/lang/String;IIILcom/mojang/blaze3d/systems/GpuDevice;ILcom/mojang/blaze3d/GraphicsWorkarounds;)V"))
    private static void sable$sizeOwnedArena(Args args) {
        if (SableRenderBudget.active()) args.set(2, (Integer)args.get(5));
    }
}
