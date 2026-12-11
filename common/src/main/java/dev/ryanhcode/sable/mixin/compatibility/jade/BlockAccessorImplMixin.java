package dev.ryanhcode.sable.mixin.compatibility.jade;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import snownee.jade.Jade;

@Mixin(Jade.class)
public class BlockAccessorImplMixin {

    @WrapOperation(method = "isOutOfReach", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;distSqr(Lnet/minecraft/core/Vec3i;)D"))
    private static double sable$distSqr(final BlockPos instance, final Vec3i vec3i, final Operation<Double> original, @Local(argsOnly = true) final net.minecraft.server.level.ServerPlayer player) {
        return Sable.HELPER.distanceSquaredWithSubLevels(player.level(), instance.getX(), instance.getY(), instance.getZ(), vec3i.getX(), vec3i.getY(), vec3i.getZ());
    }
}
