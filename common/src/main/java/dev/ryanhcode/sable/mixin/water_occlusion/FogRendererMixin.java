package dev.ryanhcode.sable.mixin.water_occlusion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.mixinterface.water_occlusion.CameraWaterOcclusionExtension;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * For now, we're okay with water fog in the camera.
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {

    @WrapOperation(method = "getFogType", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getFluidInCamera()Lnet/minecraft/world/level/material/FogType;"))
    private FogType sable$getFluidinCamera(final Camera instance, final Operation<FogType> original) {
        final CameraWaterOcclusionExtension camera = (CameraWaterOcclusionExtension) Minecraft.getInstance().gameRenderer.getMainCamera();
        camera.sable$setIgnoreOcclusion(true);
        try { return original.call(instance); }
        finally { camera.sable$setIgnoreOcclusion(false); }
    }

}
