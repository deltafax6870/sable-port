package portchecks.storage;

import dev.ryanhcode.sable.port.SableNbt;
import dev.ryanhcode.sable.port.SableSavedData;
import dev.ryanhcode.sable.port.SablePlotStorage;
import dev.ryanhcode.sable.mixinterface.plot.serialization.LevelChunkTicksExtension;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.BitSet;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Runs the production migration bridge against real native storage and registry contexts. */
@Mod("sable")
public final class SavedDataRuntimeChecks {
    private static int checks;
    private static final SavedDataType<State> TYPE = SableSavedData.type("sable_storage_check",
            State::new, State::new, state -> state.payload.copy());
    private static final class State extends SavedData {
        final ServerLevel level;
        final CompoundTag payload;
        State(ServerLevel level) { this(level, new CompoundTag()); }
        State(ServerLevel level, CompoundTag payload) { this.level = level; this.payload = payload.copy(); }
    }

    public SavedDataRuntimeChecks(net.neoforged.bus.api.IEventBus bus) {
        dev.ryanhcode.sable.api.physics.force.ForceGroups.register(bus);
        dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.register(bus);
        bus.addListener((net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) ->
                dev.ryanhcode.sable.network.tcp.SableDataPackets.register(event.registrar("1")));
        NeoForge.EVENT_BUS.addListener(dev.ryanhcode.sable.port.SableDataReloads::register);
        NeoForge.EVENT_BUS.addListener(SavedDataRuntimeChecks::started);
    }
    private static void check(boolean pass, String message) {
        checks++;
        if (!pass) throw new AssertionError(message);
    }
    private static SavedDataStorage storage(ServerLevel level, Path directory) {
        return new SavedDataStorage(level, directory, level.getServer().getFixerUpper(), level.registryAccess());
    }
    private static CompoundTag payload() {
        CompoundTag tag = new CompoundTag();
        BitSet occupied = new BitSet(); occupied.set(0); occupied.set(64); occupied.set(4095);
        tag.putLongArray("sub_level_occupancy", occupied.toLongArray());
        SableNbt.putUuid(tag, "SubLevelID", UUID.fromString("00000000-0000-0000-0000-000000000123"));
        CompoundTag point = new CompoundTag(); point.putDouble("x", -12.5); point.putDouble("y", 64.25); point.putDouble("z", 7.5);
        tag.put("Point", point);
        tag.putBoolean("InSubLevel", true);
        return tag;
    }
    private static void expectFailure(Runnable action, String message) {
        boolean failed = false;
        try { action.run(); } catch (RuntimeException expected) { failed = true; }
        check(failed, message);
    }
    @SuppressWarnings("unchecked")
    private static void checkPlotStorage(ServerLevel level) {
        var section = SablePlotStorage.emptySection(level, net.minecraft.world.level.biome.Biomes.DESERT);
        check(section.hasOnlyAir(), "New plot section must be empty");
        check(section.getBiomes().get(0, 0, 0).is(net.minecraft.world.level.biome.Biomes.DESERT), "Configured plot biome must be preserved");
        section.setBlockState(0, 0, 0, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        section.setBlockState(15, 15, 15, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        var encoded = SablePlotStorage.BLOCK_STATES.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, section.getStates()).getOrThrow();
        check(((CompoundTag) encoded).contains("palette"), "Legacy block-state palette key missing");
        var decoded = SablePlotStorage.BLOCK_STATES.parse(net.minecraft.nbt.NbtOps.INSTANCE, encoded).getOrThrow();
        var restored = SablePlotStorage.section(level, net.minecraft.world.level.biome.Biomes.DESERT, decoded);
        check(restored.getBlockState(0, 0, 0).is(net.minecraft.world.level.block.Blocks.STONE), "Low-corner block lost");
        check(restored.getBlockState(15, 15, 15).is(net.minecraft.world.level.block.Blocks.WATER), "High-corner block lost");
        check(restored.getBlockState(7, 3, 9).isAir(), "Empty cells must remain air");
        check(!restored.hasOnlyAir() && restored.isRandomlyTickingFluids() == section.isRandomlyTickingFluids(), "Section occupancy and ticking counts must be recomputed");
        var chunk = new net.minecraft.world.level.ChunkPos(-3, 2);
        var pos = new net.minecraft.core.BlockPos(-48, 70, 47);
        var tick = new net.minecraft.world.ticks.SavedTick<>(net.minecraft.world.level.block.Blocks.STONE, pos,
                37, net.minecraft.world.ticks.TickPriority.HIGH);
        var tickTag = SablePlotStorage.writeTicks(SablePlotStorage.BLOCK_TICK, java.util.List.of(tick));
        var legacyEntry = tickTag.getCompoundOrEmpty(0);
        check(legacyEntry.getStringOr("i", "").equals("minecraft:stone") && legacyEntry.getIntOr("t", 0) == 37,
                "Tick IDs and relative delays must preserve the legacy layout");
        check(legacyEntry.getIntOr("x", 0) == -48 && legacyEntry.getIntOr("z", 0) == 47 && legacyEntry.getIntOr("p", 0) == -1,
                "Tick coordinates and priorities must preserve the legacy layout");
        var foreign = new net.minecraft.world.ticks.SavedTick<>(net.minecraft.world.level.block.Blocks.STONE,
                new net.minecraft.core.BlockPos(-49, 70, 47), 4, net.minecraft.world.ticks.TickPriority.NORMAL);
        tickTag.add(SablePlotStorage.BLOCK_TICK.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, foreign).getOrThrow());
        var missingType = legacyEntry.copy(); missingType.putString("i", "sable:missing_test_block"); tickTag.add(missingType);
        var tag = new CompoundTag(); tag.put("block_ticks", tickTag);
        var loaded = SablePlotStorage.readTicks(SablePlotStorage.BLOCK_TICK, tag, "block_ticks", chunk);
        check(loaded.count() == 1 && loaded.hasScheduledTick(pos, tick.type()), "Unknown and out-of-chunk ticks must not discard valid entries");
        check(loaded.pack(1000).getFirst().equals(tick), "Pending tick payload must round-trip");
        var destination = new net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block>();
        ((LevelChunkTicksExtension<net.minecraft.world.level.block.Block>) destination).sable$copy(loaded);
        check(destination.count() == 1 && destination.hasScheduledTick(pos, tick.type()), "Production tick mixin must restore loaded ticks");
        destination.unpack(1000);
        var resumed = destination.poll();
        check(resumed != null && resumed.triggerTick() == 1037 && resumed.priority() == tick.priority(), "Restored ticks must resume relative to the current world time");
        var fluid = new net.minecraft.world.ticks.SavedTick<net.minecraft.world.level.material.Fluid>(net.minecraft.world.level.material.Fluids.WATER, pos,
                12, net.minecraft.world.ticks.TickPriority.NORMAL);
        tag.put("fluid_ticks", SablePlotStorage.writeTicks(SablePlotStorage.FLUID_TICK, java.util.List.of(fluid)));
        var fluidLoaded = SablePlotStorage.readTicks(SablePlotStorage.FLUID_TICK, tag, "fluid_ticks", chunk);
        fluidLoaded.unpack(2000);
        check(fluidLoaded.poll().triggerTick() == 2012, "Fluid tick delay lost");
        check(SablePlotStorage.readTicks(SablePlotStorage.BLOCK_TICK, new CompoundTag(), "block_ticks", chunk).count() == 0,
                "Missing legacy tick lists must default to empty");
    }

    private static void checkPhysicsRegistries() {
        var forces = dev.ryanhcode.sable.api.physics.force.ForceGroups.REGISTRY;
        check(dev.ryanhcode.sable.api.physics.force.ForceGroups.count() == 7, "Seven native force groups must register");
        check(net.minecraft.core.registries.BuiltInRegistries.REGISTRY.getValue(forces.key().identifier()) == forces,
                "Native force registry must be registered in the root registry");
        var gravity = dev.ryanhcode.sable.api.physics.force.ForceGroups.GRAVITY.get();
        check(forces.getKey(gravity).equals(dev.ryanhcode.sable.port.SableIds.path("gravity")), "Force-group identifier changed");
        check(gravity.color() == 0x216e55 && !gravity.defaultDisplayed(), "Force metadata changed");
        check(forces.getId(gravity) >= 0 && forces.byId(forces.getId(gravity)) == gravity, "Force registry numeric IDs must round-trip");
        check(dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.count() == 8, "Eight native physics properties must register");
        String[] names = {"mass", "inertia", "volume", "restitution", "friction", "fragile", "floating_material", "floating_scale"};
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (int i = 0; i < names.length; i++) {
            var name = dev.ryanhcode.sable.port.SableIds.path(names[i]);
            var property = dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.getPropertyType(name);
            check(property.id() == i && ids.add(property.id()), "Physics-property IDs must be unique and retain declaration order");
        }
        var mass = dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.MASS.get();
        check(mass.defaultValue().equals(1.0), "Default mass changed");
        var inertia = dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.INERTIA.get();
        check(inertia.defaultValue() == null, "Optional inertia default changed");
        var massCodec = dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.getPropertyCodec(
                dev.ryanhcode.sable.port.SableIds.path("mass"));
        check(massCodec.parse(net.minecraft.nbt.NbtOps.INSTANCE, net.minecraft.nbt.DoubleTag.valueOf(12.5)).getOrThrow().equals(12.5),
                "Native property lookup must retain the registered codec");
        expectFailure(() -> dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes.getPropertyType(
                dev.ryanhcode.sable.port.SableIds.path("missing_test_property")), "Unknown properties must be rejected");
    }

    private static void started(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            var level = server.overworld();
            Path root = Files.createTempDirectory(Path.of("."), "storage-check-");
            check(TYPE.dataFixType() == null, "Custom Sable payloads must not use a vanilla LEVEL schema");
            check(SableSavedData.dimensionDirectory(level).toRealPath().equals(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("dimensions/minecraft/overworld").toRealPath()), "Overworld path changed");
            var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
            check(nether != null && !SableSavedData.dimensionDirectory(nether).equals(SableSavedData.dimensionDirectory(level)), "Dimension paths must be isolated");
            for (boolean compressed : new boolean[]{true, false}) {
                Path dir = Files.createDirectories(root.resolve(compressed ? "compressed" : "plain"));
                Path legacyFile = dir.resolve(TYPE.id().getPath() + ".dat");
                CompoundTag expected = payload(); CompoundTag wrapped = new CompoundTag(); wrapped.put("data", expected);
                if (compressed) NbtIo.writeCompressed(wrapped, legacyFile);
                else try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(legacyFile))) { NbtIo.write(wrapped, out); }
                byte[] original = Files.readAllBytes(legacyFile);
                try (var store = storage(level, dir)) {
                    State imported = SableSavedData.getOrLoad(store, dir, level, TYPE);
                    check(imported.level == level, "Factory lost level context");
                    check(imported.payload.equals(expected), "Legacy occupancy, UUID, and tracking payload must be preserved");
                    check(imported.isDirty(), "Imported legacy data must be written in the native format");
                    check(SableSavedData.getOrLoad(store, dir, level, TYPE) == imported, "Repeated access must use the cache");
                    imported.payload.putInt("revision", 2); imported.setDirty();
                    store.saveAndJoin();
                    check(!imported.isDirty(), "Native save must clear the dirty flag");
                    check(Files.exists(TYPE.id().withSuffix(".dat").resolveAgainst(dir)), "Native namespaced file missing");
                    check(Arrays.equals(original, Files.readAllBytes(legacyFile)), "Legacy recovery copy was modified");
                }
                try (var store = storage(level, dir)) {
                    State loaded = SableSavedData.getOrLoad(store, dir, level, TYPE);
                    check(loaded.payload.getIntOr("revision", 0) == 2, "New data must take priority over a legacy copy on reload");
                    check(loaded.level == level, "Codec lost level context on reload");
                    check(!loaded.isDirty(), "Unchanged native data must remain clean");
                    check(BitSet.valueOf(loaded.payload.getLongArray("sub_level_occupancy").orElseThrow()).get(4095), "High occupancy bit lost on reload");
                }
            }
            Path oldDimension = Files.createDirectories(root.resolve("old-dimension/data"));
            Path newDimension = Files.createDirectories(root.resolve("new-dimension/data"));
            CompoundTag wrappedLegacy = new CompoundTag(); wrappedLegacy.put("data", payload());
            Path oldDimensionFile = oldDimension.resolve(TYPE.id().getPath() + ".dat");
            NbtIo.writeCompressed(wrappedLegacy, oldDimensionFile);
            try (var store = storage(level, newDimension)) {
                State imported = SableSavedData.getOrLoad(store, newDimension, level, TYPE, oldDimension);
                check(imported.payload.equals(payload()), "Old dimension data folder must import into the new layout");
            }
            check(Files.exists(oldDimensionFile), "Old dimension recovery file must be preserved");
            check(SableSavedData.legacyDimensionDirectory(level).equals(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)), "Legacy overworld directory changed");
            check(SableSavedData.legacyDimensionDirectory(nether).endsWith("DIM-1"), "Legacy Nether directory changed");
            Path fresh = Files.createDirectories(root.resolve("fresh"));
            try (var store = storage(level, fresh)) {
                State created = SableSavedData.getOrLoad(store, fresh, level, TYPE);
                check(created.payload.isEmpty() && created.level == level && created.isDirty(), "Missing data must create level-aware state");
            }
            Path alternate = Files.createDirectories(root.resolve("alternate"));
            try (var store = storage(nether, alternate)) {
                State created = SableSavedData.getOrLoad(store, alternate, nether, TYPE);
                check(created.level == nether && created.payload.isEmpty(), "Other dimensions must not share saved state");
            }
            Path corrupt = Files.createDirectories(root.resolve("corrupt"));
            Path nativeFile = TYPE.id().withSuffix(".dat").resolveAgainst(corrupt);
            Files.createDirectories(nativeFile.getParent()); Files.writeString(nativeFile, "invalid NBT");
            try (var store = storage(level, corrupt)) {
                expectFailure(() -> SableSavedData.getOrLoad(store, corrupt, level, TYPE), "Corrupt native data must not silently become empty state");
                check(Files.readString(nativeFile).equals("invalid NBT"), "Corrupt native file must be preserved");
            }
            Path invalidLegacy = Files.createDirectories(root.resolve("invalid-legacy"));
            NbtIo.writeCompressed(new CompoundTag(), invalidLegacy.resolve(TYPE.id().getPath() + ".dat"));
            try (var store = storage(level, invalidLegacy)) {
                expectFailure(() -> SableSavedData.getOrLoad(store, invalidLegacy, level, TYPE), "Invalid legacy wrapper must not silently become empty state");
                check(!Files.exists(TYPE.id().withSuffix(".dat").resolveAgainst(invalidLegacy)), "Failed import must not create replacement data");
            }
            checkPlotStorage(level);
            checkPhysicsRegistries();
            PhysicsDataRuntimeChecks.run(level, SavedDataRuntimeChecks::check);
            BlockTransferRuntimeChecks.run(level, SavedDataRuntimeChecks::check);
            PlotHolderRuntimeChecks.run(level, SavedDataRuntimeChecks::check);
            DatagramRuntimeChecks.run(SavedDataRuntimeChecks::check);
            EntityPacketRuntimeChecks.run(level, SavedDataRuntimeChecks::check);
            Files.writeString(Path.of("saved-data-checks-passed.txt"), checks + " native Sable component checks passed\n");
            System.out.println("SABLE COMPONENTS: " + checks + " checks passed");
        } catch (Exception error) { throw new IllegalStateException(error); }
        finally { server.execute(() -> server.halt(false)); }
    }
}
