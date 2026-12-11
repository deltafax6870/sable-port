package dev.ryanhcode.sable.mixin.water_occlusion;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Masks real fluid cells before the native interaction component computes height, eyes and current. */
@Mixin(EntityFluidInteraction.class)
public abstract class EntityFluidInteractionMixin implements dev.ryanhcode.sable.port.NativeFluidInteractionAccess {
    @org.spongepowered.asm.mixin.gen.Invoker("getTrackerFor")
    public abstract EntityFluidInteraction.Tracker sable$getFluidTracker(net.neoforged.neoforge.fluids.FluidType type);

    @WrapOperation(method = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/BlockGetter;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState sable$occludeFluid(BlockGetter level, BlockPos pos, Operation<FluidState> original,
            @Local(argsOnly = true) Entity entity) {
        var fluid = original.call(level, pos);
        if (fluid.isEmpty()) return fluid;
        var container = WaterOcclusionContainer.getContainer(entity.level());
        if (container != null && (container.isOccluded(entity.getBoundingBox().getCenter())
                || container.isOccluded(entity.position())
                || container.isOccluded(new Vec3(entity.getX(), entity.getEyeY(), entity.getZ()))))
            return Fluids.EMPTY.defaultFluidState();
        return fluid;
    }
    @org.spongepowered.asm.mixin.injection.Inject(method = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)V", at = @At("TAIL"))
    private void sable$posedFluids(Entity entity, java.util.function.Predicate<net.neoforged.neoforge.fluids.FluidType> push,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        dev.ryanhcode.sable.port.SableSublevelFluids.update(entity, (EntityFluidInteraction)(Object)this, push);
    }
}
