package dev.ryanhcode.sable.api;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.index.SableTags;
import dev.ryanhcode.sable.port.SableBlockTransfer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import dev.ryanhcode.sable.sublevel.tracking_points.TrackingPoint;
import dev.ryanhcode.sable.util.BoundedBitVolume3i;
import dev.ryanhcode.sable.util.LevelAccelerator;
import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.*;

/**
 * Utility class for mass movement of collections of blocks between world and plot.
 */
public class SubLevelAssemblyHelper {

    /**
     * Assembles a collection of blocks into a sub-level.
     *
     * @param level  the level in which the blocks are located
     * @param anchor the block that will be placed at the center of the sub-level
     * @param blocks all blocks that will be assembled into the sub-level
     * @param bounds the bounds in which {@link TrackingPoint tracking points} and retained entities will be moved
     */
    public static ServerSubLevel assembleBlocks(final ServerLevel level, final BlockPos anchor, final Iterable<BlockPos> blocks, final BoundingBox3ic bounds) {
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        assert container != null;

        final SubLevelPhysicsSystem physicsSystem = container.physicsSystem();
        final SubLevel containingSubLevel = Sable.HELPER.getContaining(level, anchor);
        final Pose3d pose = new Pose3d();

        pose.position().set(anchor.getX() + 0.5, anchor.getY() + 0.5, anchor.getZ() + 0.5);

        final Vector3d containingAngularVelocity = new Vector3d();
        final Vector3d containingLinearVelocity = new Vector3d();
        final Pose3d containingPose;

        if (containingSubLevel != null) {
            if (containingSubLevel.isRemoved()) {
                throw new RuntimeException("Sub-level assembly attempted inside plot of already removed sub-level");
            }

            containingPose = new Pose3d(containingSubLevel.logicalPose());

            containingPose.transformPosition(pose.position());
            pose.orientation().set(containingPose.orientation());

            final RigidBodyHandle containingHandle = physicsSystem.getPhysicsHandle((ServerSubLevel) containingSubLevel);

            containingHandle.getLinearVelocity(containingLinearVelocity);
            containingHandle.getAngularVelocity(containingAngularVelocity);
        } else {
            containingPose = null;
        }

        final ServerSubLevel subLevel = (ServerSubLevel) container.allocateNewSubLevel(pose);

        final LevelPlot plot = subLevel.getPlot();
        plot.newEmptyChunk(plot.getCenterChunk());

        final BlockPos plotAnchor = plot.getCenterBlock();
        final SubLevelAssemblyHelper.AssemblyTransform transform = new SubLevelAssemblyHelper.AssemblyTransform(anchor, plotAnchor, 0, Rotation.NONE, level);
        SubLevelAssemblyHelper.moveOtherStuff(level, transform, blocks, bounds);
        SubLevelAssemblyHelper.moveBlocks(level, transform, blocks);

        final Vector3dc centerOfMass = subLevel.getMassTracker().getCenterOfMass();
        Vec3 subLevelCenter = Vec3.atLowerCornerOf(anchor);

        if (centerOfMass != null) {
            subLevelCenter = subLevelCenter
                    .subtract(Vec3.atLowerCornerOf(plotAnchor))
                    .add(centerOfMass.x(), centerOfMass.y(), centerOfMass.z());
        } else {
            subLevel.logicalPose().rotationPoint()
                    .set(plotAnchor.getX() + 0.5, plotAnchor.getY() + 0.5, plotAnchor.getZ() + 0.5);
        }

        subLevel.logicalPose().position().set(subLevelCenter.x, subLevelCenter.y, subLevelCenter.z);

        final PhysicsPipeline pipeline = physicsSystem.getPipeline();

        if (containingSubLevel != null) {
            kickFromContainingSubLevel(pipeline, subLevel, containingLinearVelocity, containingAngularVelocity, containingPose, !containingSubLevel.isRemoved() ? containingSubLevel : null);
        }

        if (!subLevel.isRemoved()) {
            pipeline.teleport(subLevel, subLevel.logicalPose().position(), subLevel.logicalPose().orientation());
        }

        subLevel.updateLastPose();

        SubLevelAssemblyHelper.moveTrackingPoints(level, bounds, subLevel, transform);

        return subLevel;
    }

    @ApiStatus.Internal
    public static void kickFromContainingSubLevel(final ServerLevel level,
                                                  final SubLevelPhysicsSystem physicsSystem,
                                                  final PhysicsPipeline pipeline,
                                                  final ServerSubLevel subLevel,
                                                  final SubLevel containingSubLevel) {

        final RigidBodyHandle containingHandle = physicsSystem.getPhysicsHandle((ServerSubLevel) containingSubLevel);
        final Vector3d linearVelocity = containingHandle.getLinearVelocity(new Vector3d());
        final Vector3d angularVelocity = containingHandle.getAngularVelocity(new Vector3d());
        final Pose3d containingPose = containingSubLevel.logicalPose();

        kickFromContainingSubLevel(pipeline, subLevel, linearVelocity, angularVelocity, containingPose, containingSubLevel);
    }

    @ApiStatus.Internal
    private static void kickFromContainingSubLevel(final PhysicsPipeline pipeline,
                                                   final ServerSubLevel subLevel,
                                                   final Vector3d containingLinearVelocity,
                                                   final Vector3d containingAngularVelocity,
                                                   final Pose3d containingPose,
                                                   @Nullable final SubLevel containingSubLevel) {
        final Pose3d originalPose = new Pose3d(subLevel.logicalPose());


        // re-transform after center of mass is fixed
        // we don't need to set the orientation again as it couldn't have changed
        containingPose.transformPosition(subLevel.logicalPose().position());

        final Vector3d localPos = subLevel.logicalPose().position().sub(containingPose.position(), new Vector3d());
        if (!subLevel.isRemoved()) {
            pipeline.addLinearAndAngularVelocity(subLevel, containingAngularVelocity.cross(localPos, localPos).add(containingLinearVelocity), containingAngularVelocity);
        }

        if (containingSubLevel != null) {
            subLevel.setSplitFrom((ServerSubLevel) containingSubLevel, originalPose);
        }
    }

    /**
     * Attempts to gather all connected blocks from a given assembly origin. <br/>
     * searches in a 3x3x3 area around every block
     *
     * @param gatherOrigin            Origin of the gathering process.
     * @param level                   The level this gathering is taking place in.
     * @param maximumBlocksToAssemble the maximum blocks to gather.
     * @param frontierPredicate       A specific predicate analysed per blockpos visited that is not an AIR block. Exposes the current BlockPos candidate and its blockstate.
     * @return a {@link GatherResult gather result} that holds the blocks gathered, bounds of the volume, and an error state if gathering was unsuccessful.
     */
    public static @NotNull SubLevelAssemblyHelper.GatherResult gatherConnectedBlocks(final BlockPos gatherOrigin, final ServerLevel level, final int maximumBlocksToAssemble, @Nullable final FrontierPredicate frontierPredicate) {
        final LinkedHashSet<Pair<BlockPos, BlockState>> frontier = new LinkedHashSet<>(1 << 12);
        final Set<BlockPos> blocks = new ObjectOpenHashSet<>(1 << 10);
        final LevelAccelerator accelerator = new LevelAccelerator(level);

        final BlockState gatherOriginState = accelerator.getBlockState(gatherOrigin);

        if (gatherOriginState.isAir()) {
            return new GatherResult(null, 0, null, GatherResult.State.NO_BLOCKS);
        }

        frontier.add(Pair.of(gatherOrigin, gatherOriginState));

        int minX = gatherOrigin.getX(), minY = gatherOrigin.getY(), minZ = gatherOrigin.getZ();
        int maxX = gatherOrigin.getX(), maxY = gatherOrigin.getY(), maxZ = gatherOrigin.getZ();


        int blockCount = 0;
        final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        while (!frontier.isEmpty()) {
            final Pair<BlockPos, BlockState> pair = frontier.removeFirst();
            final BlockPos pos = pair.key();

            blockCount++;
            if (blockCount > maximumBlocksToAssemble) {
                return new GatherResult(null, blockCount, null, GatherResult.State.TOO_MANY_BLOCKS);
            }

            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());

            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());

            blocks.add(pos);

            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x == 0 && y == 0 && z == 0) {
                            continue;
                        }

                        // don't connect corners, only edges
                        final int absTotal = Math.abs(x) + Math.abs(y) + Math.abs(z);
                        if (absTotal == 3) {
                            continue;
                        }

                        final BlockPos candidate = mutablePos.set(pos.getX() + x, pos.getY() + y, pos.getZ() + z);

                        if (frontier.contains(candidate)) {
                            continue;
                        }

                        final Direction direction = absTotal == 1 ? Direction.getNearest(x, y, z, null) : null;
                        final BlockState candidateState = accelerator.getBlockState(candidate);

                        if (candidateState.isAir()) {
                            continue;
                        }

                        if (frontierPredicate != null && !frontierPredicate.isValidConnection(pos, pair.second(), candidate, candidateState, direction)) {
                            continue;
                        }

                        if (!blocks.contains(candidate)) {
                            frontier.add(Pair.of(candidate.immutable(), candidateState));
                        }
                    }
                }
            }
        }

        final BoundingBox3i bounds = new BoundingBox3i(
                minX, minY, minZ,
                maxX, maxY, maxZ
        );

        if (blocks.isEmpty()) {
            return new GatherResult(null, blockCount, null, GatherResult.State.NO_BLOCKS);
        }

        return new GatherResult(blocks, blockCount, bounds, GatherResult.State.SUCCESS);
    }

    public static void moveTrackingPoints(final ServerLevel level, final BoundingBox3ic bounds, final ServerSubLevel subLevel, final AssemblyTransform transform) {
        final SubLevelTrackingPointSavedData data = SubLevelTrackingPointSavedData.getOrLoad(level);
        final Iterable<Pair<UUID, TrackingPoint>> points = data.getAllTrackingPoints(bounds);

        for (final Pair<UUID, TrackingPoint> entry : points) {
            final UUID key = entry.key();
            final TrackingPoint point = new TrackingPoint(
                    subLevel != null,
                    subLevel != null ? subLevel.getUniqueId() : null,
                    subLevel != null ? subLevel.getLastSerializationPointer() : null,
                    JOMLConversion.toJOML(transform.apply(JOMLConversion.toMojang(entry.value().point()))),
                    entry.value().globalPlaceholderPosition()
            );

            data.setTrackingPoint(key, point);
        }
    }

    public static void moveOtherStuff(final ServerLevel level, final AssemblyTransform transform, final Iterable<BlockPos> blocks, final BoundingBox3ic bounds) {
        final List<Entity> entities = level.getEntitiesOfClass(Entity.class, bounds.toAABB().inflate(2.0));
        final boolean needsBitSet = needsBitSet(level, bounds, entities);

        if (!needsBitSet) return;

        final BoundedBitVolume3i volume = BoundedBitVolume3i.fromBlocks(blocks);
        assert volume != null;

        for (final Entity entity : entities) {
            boolean moveEntity = false;

            if (entity instanceof final HangingEntity hangingEntity) {
                moveEntity = BlockPos.betweenClosedStream(hangingEntity.calculateSupportBox()).anyMatch(blockPos ->
                        volume.getOccupied(blockPos.getX(), blockPos.getY(), blockPos.getZ()));
            }

            if (moveEntity) {
                entity.setPos(transform.apply(entity.position()));
            }
        }
    }

    private static boolean needsBitSet(final ServerLevel level, final BoundingBox3ic bounds, final List<Entity> entities) {
        return !entities.isEmpty();
    }

    /**
     * For what good is the movement of a king if his people do not follow?
     */
    public static void moveBlocks(final ServerLevel level, final AssemblyTransform transform, final Iterable<BlockPos> blocks) {
        final ServerLevel resultingLevel = transform.resultingLevel;

        final LevelAccelerator accelerator = new LevelAccelerator(level);
        final LevelAccelerator resultingAccelerator = new LevelAccelerator(resultingLevel);
        final BlockState airState = Blocks.AIR.defaultBlockState();

        final Map<BlockPos, BlockState> movedStates = new LinkedHashMap<>();

        BlockPos firstBlock = null;
        Vector2i chunkBoundsMin = null;
        Vector2i chunkBoundsMax = null;
        for (final BlockPos block : blocks) {
            if (firstBlock == null) {
                firstBlock = block;
            }
            final ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(transform.apply(block));

            final Vector2i jomlChunkPos = new Vector2i(chunk.x(), chunk.z());
            if (chunkBoundsMin == null) {
                chunkBoundsMin = new Vector2i(jomlChunkPos);
                chunkBoundsMax = new Vector2i(jomlChunkPos);
            }

            chunkBoundsMin.min(jomlChunkPos);
            chunkBoundsMax.max(jomlChunkPos);
        }

        if (firstBlock == null) return;

        final SubLevel subLevel = Sable.HELPER.getContaining(level, transform.apply(firstBlock));
        if (subLevel != null) {
            final LevelPlot plot = subLevel.getPlot();

            for (int chunkX = chunkBoundsMin.x; chunkX <= chunkBoundsMax.x; chunkX++) {
                for (int chunkZ = chunkBoundsMin.y; chunkZ <= chunkBoundsMax.y; chunkZ++) {
                    if (plot.getChunkHolder(plot.toLocal(new ChunkPos(chunkX, chunkZ))) == null) {
                        plot.newEmptyChunk(new ChunkPos(chunkX, chunkZ));
                    }
                }
            }
        }

        for (final BlockPos block : blocks) {
            final BlockState state = accelerator.getBlockState(block);
            final BlockPos newPos = transform.apply(block);
            if (resultingLevel == level && newPos.equals(block)) continue;

            try {
                final BlockState subLevelState = transform.apply(state);

                if (state.getBlock() instanceof final BlockSubLevelAssemblyListener listener) {
                    listener.beforeMove(level, resultingLevel, state, block, newPos);
                }

                final BlockEntity blockEntity = level.getBlockEntity(block);

                CompoundTag tag = null;

                if (blockEntity != null) {
                    tag = blockEntity.saveWithFullMetadata(level.registryAccess());

                    tag.putInt("x", newPos.getX());
                    tag.putInt("y", newPos.getY());
                    tag.putInt("z", newPos.getZ());
                }

                final LevelChunk chunk = resultingAccelerator.getChunk(SectionPos.blockToSectionCoord(newPos.getX()), SectionPos.blockToSectionCoord(newPos.getZ()));
                SableBlockTransfer.place(resultingLevel, chunk, newPos, subLevelState, tag);
                movedStates.put(block.immutable(), subLevelState);

                if (state.getBlock() instanceof final BlockSubLevelAssemblyListener listener) {
                    listener.afterMove(level, resultingLevel, state, block, newPos);
                }

            } catch (final Exception e) {
                Sable.LOGGER.error("Failed to move block {} at {} to {}", state, block, newPos, e);
            }
        }

        for (final BlockPos untransformed : movedStates.keySet()) {
            final BlockPos pos = transform.apply(untransformed);

            try {
                final LevelChunk levelchunk = resultingAccelerator.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
                final BlockState subLevelState = movedStates.get(untransformed);
                SubLevelAssemblyHelper.markAndNotifyBlock(resultingLevel, pos, levelchunk, airState, subLevelState, 3, 512);
            } catch (final Exception e) {
                Sable.LOGGER.error("Failed to mark & notify block {} (untransformed = {})", pos, untransformed, e);
            }

        }

        // destroy all the old blocks
        for (final BlockPos block : movedStates.keySet()) {
            try {
                final LevelChunk chunk = accelerator.getChunk(SectionPos.blockToSectionCoord(block.getX()),
                        SectionPos.blockToSectionCoord(block.getZ()));

                final BlockState sourceState = chunk.getBlockState(block);
                final BlockEntity sourceEntity = level.getBlockEntity(block);
                if (sourceState.is(SableTags.SILENT_ASSEMBLY_REMOVAL)) level.removeBlockEntity(block);
                else SableBlockTransfer.clearSource(sourceEntity);
                chunk.setBlockState(block, airState, SableBlockTransfer.FLAGS);
                level.updatePOIOnBlockStateChange(block, sourceState, airState);
            } catch (final Exception e) {
                Sable.LOGGER.error("Failed to destroy old block during assembly {}", block, e);
            }
        }

        for (final BlockPos block : movedStates.keySet()) {
            final BlockState subLevelState = airState;
            level.sendBlockUpdated(block, Blocks.STONE.defaultBlockState(), subLevelState, 3);
        }
    }

    public static void markAndNotifyBlock(final Level level, final BlockPos pPos, @Nullable final LevelChunk levelchunk, final BlockState oldState, final BlockState newState, final int pFlags, final int pRecursionLeft) {
        level.markAndNotifyBlock(pPos, levelchunk, oldState, newState, pFlags, pRecursionLeft);
    }

    @FunctionalInterface
    public interface FrontierPredicate {

        /**
         * @param originPos     the pos that is attempting to connect to `pos`
         * @param originState   the state that is attempting to connect to `pos`
         * @param pos           the block we are trying to connect to
         * @param state         the state of the block we are trying to connect to
         * @param directionFrom the direction we are checking connection from, or null if the connection is along diagonals
         * @return if the connection is valid
         */
        boolean isValidConnection(BlockPos originPos, BlockState originState, BlockPos pos, BlockState state, @Nullable Direction directionFrom);

    }

    /**
     * Transform for assembly/dissasembly
     */
    public static class AssemblyTransform {

        private final BlockPos anchorPos;
        private final BlockPos resultingAnchorPos;

        /**
         * 90-degree counter clockwise increments
         */
        private final int angle;
        private final Rotation rotation;

        private final ServerLevel resultingLevel;

        public AssemblyTransform(final BlockPos anchorPos,
                                 final BlockPos resultingAnchorPos,
                                 final int angle,
                                 final Rotation rotation,
                                 final ServerLevel resultingLevel) {
            this.anchorPos = anchorPos;
            this.resultingAnchorPos = resultingAnchorPos;
            this.angle = angle;
            this.rotation = rotation;
            this.resultingLevel = resultingLevel;
        }

        public Vec3 apply(Vec3 pos) {
            pos = pos.subtract(this.anchorPos.getCenter())
                    .yRot((float) (this.angle * Math.PI / 2.0))
                    .add(this.resultingAnchorPos.getCenter());
            return pos;
        }

        public BlockPos apply(final BlockPos pos) {
            return BlockPos.containing(this.apply(pos.getCenter()));
        }

        public BlockState apply(BlockState state) {
            final Block block = state.getBlock();

            if (block instanceof BellBlock) {
                if (state.getValue(BlockStateProperties.BELL_ATTACHMENT) == BellAttachType.DOUBLE_WALL)
                    state = state.setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.SINGLE_WALL);
                return state.setValue(BellBlock.FACING,
                        this.rotation.rotate(state.getValue(BellBlock.FACING)));
            }

            return state.rotate(this.rotation);
        }

        public ServerLevel getLevel() {
            return this.resultingLevel;
        }

        public Rotation getRotation() {
            return this.rotation;
        }
    }

    /**
     * The result of {@link SubLevelAssemblyHelper#gatherConnectedBlocks(BlockPos, ServerLevel, int, FrontierPredicate)}  gather connected blocks.
     *
     * @param blocks        The blocks gathered during the process.
     * @param boundingBox   The total bounding box for this gathering
     * @param checkedBlocks How many blocks were checked in the process.
     * @param assemblyState The error state of this process.
     */
    public record GatherResult(@Nullable Set<BlockPos> blocks, int checkedBlocks, @Nullable BoundingBox3i boundingBox,
                               State assemblyState) {
        public enum State {
            SUCCESS("commands.sable.sub_level.assemble.connected.success"),
            TOO_MANY_BLOCKS("commands.sable.sub_level.assemble.connected.too_many_blocks"),
            NO_BLOCKS("commands.sable.sub_level.assemble.no_blocks");

            public final String errorKey;

            State(final String errorKey) {
                this.errorKey = errorKey;
            }
        }
    }
}
