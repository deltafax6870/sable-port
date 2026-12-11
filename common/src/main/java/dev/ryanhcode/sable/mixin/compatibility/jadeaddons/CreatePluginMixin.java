package dev.ryanhcode.sable.mixin.compatibility.jadeaddons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import snownee.jadeaddons.create.CreatePlugin;

@Mixin(CreatePlugin.class)
public class CreatePluginMixin {

	@WrapOperation(method = "lambda$registerClient$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
	private static Vec3 sable$getEyePosition(final Player instance, final float f, final Operation<Vec3> original, @Local(argsOnly = true) final Entity e) {
		final ClientSubLevel subLevel = (ClientSubLevel) Sable.HELPER.getContaining(e);
		if(subLevel != null) {
			return subLevel.renderPose().transformPositionInverse(original.call(instance, f));
		}
		return original.call(instance, f);
	}

	@WrapOperation(method = "lambda$registerClient$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getViewVector(F)Lnet/minecraft/world/phys/Vec3;"))
private static Vec3 sable$getViewVector(final Player instance, final float f, final Operation<Vec3> original, @Local(argsOnly = true) final Entity e) {
		final ClientSubLevel subLevel = (ClientSubLevel) Sable.HELPER.getContaining(e);
		if(subLevel != null) {
			return subLevel.renderPose().transformNormalInverse(original.call(instance, f));
		}
		return original.call(instance, f);
	}

}
