package portchecks.storage;

import dev.ryanhcode.sable.port.SableBlockTransfer;
import dev.ryanhcode.sable.sublevel.plot.HeatDataChunkSection;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

final class PlotHolderRuntimeChecks {
    static void run(ServerLevel level, BiConsumer<Boolean, String> check) {
        ChunkPos position = new ChunkPos(12, -8);
        var chunk = new LevelChunk(level, position);
        BlockPos low = new BlockPos(position.getMinBlockX() + 1, level.getMinY() + 1, position.getMinBlockZ() + 2);
        BlockPos high = new BlockPos(position.getMinBlockX() + 15, level.getMinY() + 31, position.getMinBlockZ() + 14);
        chunk.setBlockState(low, Blocks.STONE.defaultBlockState(), SableBlockTransfer.FLAGS);
        var holder = PlotChunkHolder.create(level, position, level.getLightEngine(), chunk);
        check.accept(holder.getTickingChunkFuture().join().orElse(null) == chunk, "Native ticking future must resolve the plot chunk");
        check.accept(holder.getEntityTickingChunkFuture().join().orElse(null) == chunk, "Native entity-ticking future must resolve the plot chunk");
        check.accept(holder.getFullChunkFuture().join().orElse(null) == chunk, "Native full-chunk future must resolve the plot chunk");
        check.accept(holder.getFullStatus() == FullChunkStatus.ENTITY_TICKING, "Plot chunks must retain entity-ticking status");
        check.accept(!holder.isReadyForSaving() && !holder.wasAccessibleSinceLastSave(), "Plot chunks must use Sable storage rather than ordinary region saving");
        var bounds = holder.getBoundingBox();
        check.accept(bounds != null && bounds.minX() == 1 && bounds.maxX() == 1 && bounds.minY() == low.getY(),
                "Initial local bounds must handle negative world heights");
        chunk.setBlockState(high, Blocks.STONE.defaultBlockState(), SableBlockTransfer.FLAGS);
        holder.handleBlockChange(15, high.getY(), 14, Blocks.AIR.defaultBlockState(), Blocks.STONE.defaultBlockState());
        bounds = holder.getBoundingBox();
        check.accept(bounds.maxX() == 15 && bounds.maxY() == high.getY() && bounds.maxZ() == 14, "Placed blocks must expand plot bounds");
        chunk.setBlockState(high, Blocks.AIR.defaultBlockState(), SableBlockTransfer.FLAGS);
        holder.handleBlockChange(15, high.getY(), 14, Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        check.accept(holder.getBoundingBox().maxX() == 1 && holder.getBoundingBox().maxY() == low.getY(), "Removed boundary blocks must shrink plot bounds");
        check.accept(holder.blockChanged(low), "First block change must notify the native chunk broadcaster");
        check.accept(!holder.blockChanged(low), "Repeated changes must retain the native already-dirty result");
        var heat = new HeatDataChunkSection(); heat.set(1, 2, 3, (short) 17);
        holder.setHeatSection(level.getMinSectionY(), heat);
        check.accept(holder.getHeatSection(level.getMinSectionY()).get(1, 2, 3) == 17, "Heat sections must use the world's minimum section coordinate");
        check.accept(holder.getHeatSection(level.getMinSectionY() - 1) == null && holder.getHeatSection(level.getMaxSectionY() + 1) == null,
                "Out-of-range heat sections must be ignored");
    }
}
