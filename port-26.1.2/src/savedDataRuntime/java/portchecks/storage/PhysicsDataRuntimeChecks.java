package portchecks.storage;

import com.mojang.serialization.JsonOps;
import dev.ryanhcode.sable.mixinterface.block_properties.BlockStateExtension;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundDimensionPhysicsPacket;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundFloatingBlockMaterialPacket;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundPhysicsPropertyPacket;
import dev.ryanhcode.sable.physics.config.FloatingBlockMaterialDataHandler;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertiesDefinitionLoader;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysics;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.port.SableIds;
import io.netty.buffer.Unpooled;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.joml.Vector3d;

final class PhysicsDataRuntimeChecks {
    static void run(ServerLevel level, BiConsumer<Boolean, String> check) {
        var physics = DimensionPhysicsData.of(level);
        check.accept(physics.priority() == 7000, "Native dimension listener did not load the test datapack");
        check.accept(DimensionPhysicsData.getGravity(level).equals(new Vector3d(0, -20, 0)), "Configured gravity lost");
        check.accept(Math.abs(DimensionPhysicsData.getUniversalDrag(level) - 0.09) < 1.0e-6, "Missing drag must retain default value");
        check.accept(Math.abs(DimensionPhysicsData.getAirPressure(level, new Vector3d(0, level.getSeaLevel(), 0)) - 2.0) < 1.0e-9,
                "Configured pressure must multiply the default altitude curve");
        var defaults = DimensionPhysics.createDefault(level);
        var curve = defaults.pressureFunction().orElseThrow();
        check.accept(Math.abs(curve.evaluateFunction(level.getSeaLevel()) - 1.0) < 1.0e-9, "Sea-level pressure changed");
        check.accept(curve.evaluateFunction(level.dimensionType().minY() + level.dimensionType().logicalHeight()) == 0,
                "Pressure must reach zero at the logical build limit");
        var json = DimensionPhysics.CODEC.encodeStart(JsonOps.INSTANCE, defaults).getOrThrow();
        var restored = DimensionPhysics.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        check.accept(restored.baseGravity().orElseThrow().equals(defaults.baseGravity().orElseThrow()), "Gravity vector codec changed");
        check.accept(restored.pressureFunction().orElseThrow().getPoints().equals(curve.getPoints()), "Pressure curve codec changed");
        var bytes = Unpooled.buffer();
        try {
            var packet = DimensionPhysicsData.compilePacket();
            ClientboundDimensionPhysicsPacket.CODEC.encode(bytes, packet);
            var read = ClientboundDimensionPhysicsPacket.CODEC.decode(bytes);
            check.accept(read.dimensionPhysics().size() == 1 && read.dimensionPhysics().getFirst().baseGravity().orElseThrow().y == -20,
                    "Dimension data must survive native packet encoding");
            check.accept(!bytes.isReadable(), "Dimension payload decoder must consume the full payload");
        } finally { bytes.release(); }

        var loader = PhysicsBlockPropertiesDefinitionLoader.INSTANCE;
        check.accept(loader.getDefinitions().size() == 3, "Native block-properties listener did not load every definition");
        loader.applyAll();
        var stone = (BlockStateExtension) Blocks.STONE.defaultBlockState();
        check.accept(stone.sable$getProperty(PhysicsBlockPropertyTypes.MASS.get()).equals(9.0), "Tag definition must override lower-priority mass");
        check.accept(stone.sable$getProperty(PhysicsBlockPropertyTypes.FRICTION.get()).equals(0.5), "Tag-selected friction lost");
        var single = (BlockStateExtension) Blocks.OAK_SLAB.defaultBlockState();
        var doubleSlab = (BlockStateExtension) Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
        check.accept(single.sable$getProperty(PhysicsBlockPropertyTypes.MASS.get()).equals(2.0), "Base block-state property lost");
        check.accept(doubleSlab.sable$getProperty(PhysicsBlockPropertyTypes.MASS.get()).equals(4.0), "Block-state override lost");
        check.accept(single.sable$getProperty(PhysicsBlockPropertyTypes.FRICTION.get()).equals(1.0), "Unset properties must retain their defaults");
        bytes = Unpooled.buffer();
        try {
            var definition = loader.getDefinitions().iterator().next();
            ClientboundPhysicsPropertyPacket.CODEC.encode(bytes, new ClientboundPhysicsPropertyPacket(definition));
            var read = ClientboundPhysicsPropertyPacket.CODEC.decode(bytes);
            check.accept(read.definition().equals(definition), "Block-property synchronization payload changed");
        } finally { bytes.release(); }

        var material = FloatingBlockMaterialDataHandler.allMaterials.get(SableIds.path("check_material"));
        check.accept(material != null && material.liftStrength() == 3.5 && material.scaleWithPressure(), "Native floating-material listener lost material data");
        bytes = Unpooled.buffer();
        try {
            var packet = new ClientboundFloatingBlockMaterialPacket(SableIds.path("check_material"), material);
            ClientboundFloatingBlockMaterialPacket.CODEC.encode(bytes, packet);
            var read = ClientboundFloatingBlockMaterialPacket.CODEC.decode(bytes);
            check.accept(read.equals(packet), "Floating-material synchronization payload changed");
        } finally { bytes.release(); }
    }
}
