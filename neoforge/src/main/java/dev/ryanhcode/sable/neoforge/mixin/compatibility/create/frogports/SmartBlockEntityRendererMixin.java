package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.frogports;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(SmartBlockEntityRenderer.class)
public class SmartBlockEntityRendererMixin<T extends SmartBlockEntity> {

    @ModifyExpressionValue(method = "submitNameplateOnHover", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/CameraRenderState;orientation:Lorg/joml/Quaternionf;"))
    private Quaternionf sable$renderNameTag(final Quaternionf original, @Local(argsOnly = true) final T be) {
        final SubLevel subLevel = Sable.HELPER.getContaining(be);

        if (subLevel == null) {
            return original;
        }

        final Quaterniondc subLevelOrientation = ((ClientSubLevel) subLevel).renderPose().orientation();
        return new Quaternionf(original).premul(new Quaternionf(subLevelOrientation).conjugate());
    }

}
