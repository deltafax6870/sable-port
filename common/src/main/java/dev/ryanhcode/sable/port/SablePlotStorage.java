package dev.ryanhcode.sable.port;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import org.slf4j.Logger;

/** Native palette and scheduled-tick codecs that retain Sable's existing plot NBT layout. */
public final class SablePlotStorage {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Codec<PalettedContainer<BlockState>> BLOCK_STATES = PalettedContainer.codecRW(
            BlockState.CODEC, Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY), Blocks.AIR.defaultBlockState());
    public static final Codec<SavedTick<Block>> BLOCK_TICK = SavedTick.codec(BuiltInRegistries.BLOCK.byNameCodec());
    public static final Codec<SavedTick<Fluid>> FLUID_TICK = SavedTick.codec(BuiltInRegistries.FLUID.byNameCodec());

    private SablePlotStorage() {}

    public static LevelChunkSection emptySection(Level level, ResourceKey<Biome> biome) {
        return section(level, biome, level.palettedContainerFactory().createForBlockStates());
    }

    public static LevelChunkSection section(Level level, ResourceKey<Biome> biome, PalettedContainer<BlockState> states) {
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        PalettedContainer<Holder<Biome>> palette = new PalettedContainer<>(biomes.getOrThrow(biome),
                level.palettedContainerFactory().biomeStrategy());
        return new LevelChunkSection(states, palette);
    }

    public static <T> ListTag writeTicks(Codec<SavedTick<T>> codec, List<SavedTick<T>> ticks) {
        return (ListTag) codec.listOf().encodeStart(NbtOps.INSTANCE, ticks).getOrThrow();
    }

    public static <T> LevelChunkTicks<T> readTicks(Codec<SavedTick<T>> codec, CompoundTag tag, String key, ChunkPos chunk) {
        List<SavedTick<T>> ticks = new ArrayList<>();
        for (Tag entry : SableNbt.list(tag, key, Tag.TAG_COMPOUND)) {
            // A missing modded tick type must not discard other valid ticks in this chunk.
            codec.parse(NbtOps.INSTANCE, entry)
                    .resultOrPartial(error -> LOGGER.warn("Failed to read plot {} entry: {}", key, error))
                    .ifPresent(ticks::add);
        }
        return new LevelChunkTicks<>(SavedTick.filterTickListForChunk(ticks, chunk));
    }
}
