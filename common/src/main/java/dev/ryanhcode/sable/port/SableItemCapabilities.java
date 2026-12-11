package dev.ryanhcode.sable.port;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Bridges the native item capability to Create Adapted's legacy, non-transactional inventory API. */
@SuppressWarnings("removal")
public final class SableItemCapabilities {
    private SableItemCapabilities() {}
    public static @Nullable IItemHandler get(Level level, BlockPos pos, @Nullable Direction side) {
        var handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        return handler == null ? null : IItemHandler.of(handler);
    }
    public static @Nullable IItemHandler get(Level level, BlockPos pos, BlockState state,
            @Nullable BlockEntity entity, @Nullable Direction side) {
        var handler = level.getCapability(Capabilities.Item.BLOCK, pos, state, entity, side);
        return handler == null ? null : IItemHandler.of(handler);
    }
}
