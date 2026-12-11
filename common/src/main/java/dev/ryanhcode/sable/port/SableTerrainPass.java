package dev.ryanhcode.sable.port;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.render.dispatcher.SubLevelRenderDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.joml.Matrix4f;

/** Shared native terrain boundary for both vanilla and Sodium. */
public final class SableTerrainPass {
    private SableTerrainPass() {}
    public static void render(ChunkSectionLayerGroup group, Matrix4f view, Matrix4f projection,
            double x, double y, double z) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        var container = SubLevelContainer.getContainer(client.level);
        if (container == null) return;
        var dispatcher = SubLevelRenderDispatcher.get();
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var nativeLayer : group.layers()) {
            var type = SableBlockModels.renderType(nativeLayer);
            try (var shader = SableNativeProgram.of(type)) {
                dispatcher.renderSectionLayer(container.getAllSubLevels(), type, shader,
                        x, y, z, view, projection, partialTick);
            }
        }
        if (group == ChunkSectionLayerGroup.TRANSLUCENT) {
            for (var type : SableCustomLayers.types()) {
                try (var shader = SableNativeProgram.of(type)) {
                    dispatcher.renderSectionLayer(container.getAllSubLevels(), type, shader,
                            x, y, z, view, projection, partialTick);
                }
            }
        }
        dispatcher.renderAfterSections(container.getAllSubLevels(), x, y, z, view, projection, partialTick);
    }
}
