package dev.ryanhcode.sable.mixin.sublevel_render;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.sublevel_render.vanilla.RenderSectionExtension;
import foundry.veil.api.client.render.VeilRenderSystem;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * Fixes distance check used for priority and chunk building to take sublevels into account
 */
@Mixin(SectionRenderDispatcher.RenderSection.class)
public class RenderSectionMixin implements RenderSectionExtension {

    @Shadow
    private AABB bb;
    @Shadow
    private boolean dirty;

    @Unique
    private Set<DirtyListener> sable$listeners;
    @Unique
    private boolean sable$listening = true;

    @Inject(method = "setDirty", at = @At("HEAD"))
    public void setDirty(final boolean playerChanged, final CallbackInfo ci) {
        if (this.sable$listening && !this.dirty && this.sable$listeners != null) {
            VeilRenderSystem.renderThreadExecutor().execute(() -> {
                for (final DirtyListener listener : this.sable$listeners) {
                    listener.markDirty((SectionRenderDispatcher.RenderSection) (Object) this);
                }
            });
        }
    }

    @Inject(method = "createVertexSorting", at = @At("HEAD"), cancellable = true)
    private void sable$posedTranslucentSorting(net.minecraft.core.SectionPos section, net.minecraft.world.phys.Vec3 camera,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<com.mojang.blaze3d.vertex.VertexSorting> cir) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var sublevel = Sable.HELPER.getContaining(level, section.origin());
        if (sublevel == null) return;
        var local = sublevel.logicalPose().transformPositionInverse(camera);
        cir.setReturnValue(com.mojang.blaze3d.vertex.VertexSorting.byDistance(
                (float)(local.x - section.minBlockX()), (float)(local.y - section.minBlockY()), (float)(local.z - section.minBlockZ())));
    }

    @Override
    public void sable$addDirtyListener(final DirtyListener listener) {
        if (this.sable$listeners == null) {
            this.sable$listeners = new ObjectArraySet<>();
        }
        this.sable$listeners.add(listener);
    }

    @Override
    public void sable$setListening(final boolean listening) {
        this.sable$listening = listening;
    }
}
