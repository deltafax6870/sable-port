package dev.ryanhcode.sable.port;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Clearable;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueInput;
import org.jetbrains.annotations.Nullable;

/** Native block-state and block-entity operations used during assembly. */
public final class SableBlockTransfer {
    public static final int FLAGS = Block.UPDATE_MOVE_BY_PISTON
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;
    private SableBlockTransfer() {}

    public static void place(Level level, LevelChunk chunk, BlockPos pos, BlockState state, @Nullable CompoundTag data) {
        chunk.setBlockState(pos, state, FLAGS);
        if (chunk.getBlockState(pos) != state) throw new IllegalStateException("Assembly destination rejected the block state");
        if (data != null) {
            BlockEntity target = level.getBlockEntity(pos);
            if (target == null) throw new IllegalStateException("Assembly destination has no block entity for saved data");
            CompoundTag relocated = data.copy();
            relocated.putInt("x", pos.getX()); relocated.putInt("y", pos.getY()); relocated.putInt("z", pos.getZ());
            try (var reporter = new ProblemReporter.ScopedCollector(target.problemPath(), LogUtils.getLogger())) {
                target.loadWithComponents(TagValueInput.create(reporter, level.registryAccess(), relocated));
            }
            target.setChanged();
        }
    }

    public static void clearSource(@Nullable BlockEntity source) {
        if (source instanceof RandomizableContainer lootContainer) lootContainer.setLootTable(null);
        if (source instanceof Clearable clearable) clearable.clearContent();
    }
}
