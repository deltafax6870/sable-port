package dev.ryanhcode.sable.port;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;

/** Preserve legacy typed NBT checks and defaults through the current codec API. */
public final class SableNbt {
    public static final com.mojang.serialization.Codec<net.minecraft.core.BlockPos> BLOCK_POS_CODEC =
        com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
            com.mojang.serialization.Codec.INT.fieldOf("X").forGetter(net.minecraft.core.BlockPos::getX),
            com.mojang.serialization.Codec.INT.fieldOf("Y").forGetter(net.minecraft.core.BlockPos::getY),
            com.mojang.serialization.Codec.INT.fieldOf("Z").forGetter(net.minecraft.core.BlockPos::getZ)
        ).apply(instance, net.minecraft.core.BlockPos::new));
    public static CompoundTag writeBlockPos(net.minecraft.core.BlockPos pos) {
        return (CompoundTag) BLOCK_POS_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, pos).getOrThrow();
    }
    public static java.util.Optional<net.minecraft.core.BlockPos> readBlockPos(CompoundTag tag, String key) {
        return BLOCK_POS_CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.getCompoundOrEmpty(key)).result();
    }
    public static <E extends Enum<E>> E enumValue(String value, Class<E> type) {
        for (E constant : type.getEnumConstants()) if (constant.name().equals(value)) return constant;
        return type.getEnumConstants()[0];
    }
    public static <E extends Enum<E>> E readEnum(CompoundTag tag, String key, Class<E> type) {
        return enumValue(tag.getStringOr(key, ""), type);
    }
    public static void writeEnum(CompoundTag tag, String key, Enum<?> value) { tag.putString(key, value.name()); }
    public static final int ANY_NUMERIC = 99;
    private SableNbt() {}
    public static boolean contains(CompoundTag tag, String key, int type) {
        var value = tag.get(key);
        return value != null && (type == ANY_NUMERIC ? value instanceof NumericTag : value.getId() == type);
    }
    public static ListTag list(CompoundTag tag, String key, int elementType) {
        var list = tag.getListOrEmpty(key);
        for (var value : list) if (value.getId() != elementType) return new ListTag();
        return list;
    }
    public static UUID uuid(CompoundTag tag, String key) {
        return tag.read(key, UUIDUtil.CODEC).orElseThrow(() -> new IllegalArgumentException("Missing or invalid UUID field: " + key));
    }
    public static void putUuid(CompoundTag tag, String key, UUID value) { tag.store(key, UUIDUtil.CODEC, value); }
    public static boolean hasUuid(CompoundTag tag, String key) { return tag.read(key, UUIDUtil.CODEC).isPresent(); }
}
