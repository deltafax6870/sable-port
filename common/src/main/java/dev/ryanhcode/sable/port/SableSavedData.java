package dev.ryanhcode.sable.port;

import com.mojang.serialization.Codec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;

/** Bridges the existing Sable NBT format to native, level-aware saved-data codecs. */
public final class SableSavedData {
    private SableSavedData() {}

    public static <T extends SavedData> SavedDataType<T> type(
            String fileId, SavedDataType.Factory<T> factory,
            BiFunction<ServerLevel, CompoundTag, T> reader, Function<T, CompoundTag> writer) {
        // Sable's custom payloads have no vanilla LEVEL data-fixer schema.
        return new SavedDataType<>(Identifier.fromNamespaceAndPath("sable", fileId), factory,
                level -> CompoundTag.CODEC.xmap(tag -> reader.apply(level, tag), writer));
    }

    public static Path dimensionDirectory(ServerLevel level) {
        return DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT));
    }

    public static Path legacyDimensionDirectory(ServerLevel level) {
        Path root = level.getServer().getWorldPath(LevelResource.ROOT);
        if (level.dimension().equals(Level.OVERWORLD)) return root;
        if (level.dimension().equals(Level.NETHER)) return root.resolve("DIM-1");
        if (level.dimension().equals(Level.END)) return root.resolve("DIM1");
        return dimensionDirectory(level);
    }

    public static Path subLevelDirectory(ServerLevel level) {
        Path current = dimensionDirectory(level).resolve("sublevels");
        Path legacy = legacyDimensionDirectory(level).resolve("sublevels");
        // Keep existing region files together; do not split an old world's sub-levels across folders.
        return !Files.exists(current) && Files.isDirectory(legacy) ? legacy : current;
    }

    public static <T extends SavedData> T getOrLoad(ServerLevel level, SavedDataType<T> type) {
        return getOrLoad(level.getDataStorage(), dimensionDirectory(level).resolve("data"), level, type,
                legacyDimensionDirectory(level).resolve("data"));
    }

    /** Import a legacy flat file once, retaining the original as a recovery copy. */
    public static <T extends SavedData> T getOrLoad(
            SavedDataStorage storage, Path dataDirectory, ServerLevel level, SavedDataType<T> type,
            Path... legacyDataDirectories) {
        T current = storage.get(type);
        if (current != null) return current;

        Path currentFile = type.id().withSuffix(".dat").resolveAgainst(dataDirectory);
        if (Files.exists(currentFile)) {
            throw new IllegalStateException("Could not read Sable saved data: " + type.id());
        }

        String fileId = type.id().getPath();
        // Legacy Sable file IDs were simple filenames, never paths.
        if (fileId.contains("/")) throw new IllegalArgumentException("Invalid legacy Sable file ID");
        Path legacyFile = dataDirectory.resolve(fileId + ".dat");
        if (!Files.exists(legacyFile)) {
            for (Path directory : legacyDataDirectories) {
                Path candidate = directory.resolve(fileId + ".dat");
                if (Files.exists(candidate)) { legacyFile = candidate; break; }
            }
        }
        if (!Files.exists(legacyFile)) return storage.computeIfAbsent(type);

        try {
            CompoundTag root = storage.readTagFromDisk(
                    legacyFile, null, SharedConstants.getCurrentVersion().dataVersion().version());
            CompoundTag payload = root.getCompound("data")
                    .orElseThrow(() -> new IllegalStateException("Missing Sable saved-data payload: " + type.id()));
            Codec<T> codec = type.codecFactory().create(level);
            T imported = codec.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), payload).getOrThrow();
            storage.set(type, imported);
            return imported;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not import legacy Sable saved data: " + type.id(), exception);
        }
    }
}
