package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.physics.config.FloatingBlockMaterialDataHandler;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertiesDefinitionLoader;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Native registration for the physics data consumed by the server and synchronized to clients. */
public final class SableDataReloads {
    private SableDataReloads() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(PhysicsBlockPropertiesDefinitionLoader.ID, PhysicsBlockPropertiesDefinitionLoader.INSTANCE);
        event.addListener(DimensionPhysicsData.ReloadListener.ID, DimensionPhysicsData.ReloadListener.INSTANCE);
        event.addListener(FloatingBlockMaterialDataHandler.ReloadListener.ID, FloatingBlockMaterialDataHandler.ReloadListener.INSTANCE);
    }
}
