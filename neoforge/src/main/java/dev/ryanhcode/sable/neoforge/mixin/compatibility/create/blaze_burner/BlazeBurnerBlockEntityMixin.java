package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.blaze_burner;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerClient;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Native Create moved head tracking into its client helper; project inputs before its angle calculation. */
@Mixin(BlazeBurnerClient.class)
public class BlazeBurnerBlockEntityMixin {
    @WrapOperation(method = "tickAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"))
    private static double sable$localPlayerX(LocalPlayer player, Operation<Double> original,
            @Local(argsOnly = true) BlazeBurnerBlockEntity entity) {
        var sublevel = Sable.HELPER.getContaining(entity);
        return sublevel == null ? original.call(player) : sublevel.logicalPose().transformPositionInverse(player.getEyePosition()).x;
    }
    @WrapOperation(method = "tickAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"))
    private static double sable$localPlayerZ(LocalPlayer player, Operation<Double> original,
            @Local(argsOnly = true) BlazeBurnerBlockEntity entity) {
        var sublevel = Sable.HELPER.getContaining(entity);
        return sublevel == null ? original.call(player) : sublevel.logicalPose().transformPositionInverse(player.getEyePosition()).z;
    }
}
