package dev.ryanhcode.sable.port;

import net.minecraft.world.entity.EntityFluidInteraction;
import net.neoforged.neoforge.fluids.FluidType;

/** Invokes NeoForge's native tracker allocator without taking ownership of its storage. */
public interface NativeFluidInteractionAccess {
    EntityFluidInteraction.Tracker sable$getFluidTracker(FluidType type);
}
