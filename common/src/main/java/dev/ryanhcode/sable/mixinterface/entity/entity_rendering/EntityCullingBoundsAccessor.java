package dev.ryanhcode.sable.mixinterface.entity.entity_rendering;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Accesses each renderer’s specialized culling bounds, including leash holders. */
public interface EntityCullingBoundsAccessor {
    AABB sable$getCullingBounds(Entity entity);
}
