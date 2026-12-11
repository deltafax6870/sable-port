package dev.ryanhcode.sable.mixin.entity.entities_stick_sublevels;

import net.minecraft.world.entity.InterpolationHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(InterpolationHandler.class)
public interface InterpolationHandlerAccessor {
    @Accessor("interpolationSteps")
    int sable$getInterpolationSteps();
}
