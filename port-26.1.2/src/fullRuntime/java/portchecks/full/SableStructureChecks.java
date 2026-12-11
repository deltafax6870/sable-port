package portchecks.full;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.joml.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Exercises actual assembly, native physics, tracking packets and client meshes in the disposable world. */
final class SableStructureChecks {
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private volatile UUID id;
    private volatile boolean physicsMoved, playerCollisionVerified;
    private double standingHeight;
    private final boolean reloading = Boolean.getBoolean("sable.port.reloadCheck");
    private boolean requested;
    private volatile boolean restoredInventory;
    private static final java.nio.file.Path SCENE = java.nio.file.Path.of("structure-scene.properties");

    static String savedWorld() {
        var settings = new java.util.Properties();
        try (var reader = java.nio.file.Files.newBufferedReader(SCENE)) { settings.load(reader); }
        catch (java.io.IOException cause) { throw new IllegalStateException("No saved isolated structure scene", cause); }
        var world = settings.getProperty("world", "");
        if (!world.matches("sable-validation-[0-9]+")) throw new AssertionError("Refusing to open a non-fixture world");
        return world;
    }

    private int serverTicks;
    private ServerSubLevel structure;
    private double startingY;

    SableStructureChecks() {
        if (reloading) {
            var settings = new java.util.Properties();
            try (var reader = java.nio.file.Files.newBufferedReader(SCENE)) { settings.load(reader); }
            catch (java.io.IOException cause) { throw new IllegalStateException(cause); }
            id = UUID.fromString(settings.getProperty("structure"));
            physicsMoved = true;
        }
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::serverTick);
    }
    void update(Minecraft client, int clientTicks) {
        if (failure.get() != null) throw new AssertionError("Native structure validation failed", failure.get());
        if (requested || clientTicks < 20) return;
        requested = true;
        var server = client.getSingleplayerServer();
        if (server == null || server.isPublished()) throw new AssertionError("Structure checks require an unpublished disposable integrated server");
        if (reloading) {
            server.execute(() -> {
                try {
                    var restored = SubLevelContainer.getContainer(server.overworld()).getAllSubLevels().stream()
                            .filter(value -> id.equals(value.getUniqueId())).findFirst()
                            .orElseThrow(() -> new AssertionError("Saved moving structure was not restored"));
                    verifyInventory(restored);
                    restoredInventory = true;
                    System.out.println("Verified saved moving structure and chest inventory after a real world reload");
                } catch (Throwable cause) { failure.set(cause); }
            });
            return;
        }
        var anchor = client.player.blockPosition().offset(0, 1, 6).immutable();
        server.execute(() -> {
            try {
                var level = server.overworld();
                var container = SubLevelContainer.getContainer(level);
                var physics = container.physicsSystem();
                if (!physics.getPipeline().getClass().getSimpleName().contains("Rapier"))
                    throw new AssertionError("Structure check did not load the real Rapier physics pipeline");
                physics.setPaused(true);
                var max = anchor.offset(1, 1, 1);
                var positions = new ArrayList<BlockPos>();
                for (var pos : BlockPos.betweenClosed(anchor, max)) {
                    positions.add(pos.immutable());
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                }
                level.setBlock(max, Blocks.CHEST.defaultBlockState(), 3);
                ((net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(max)).setItem(0,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
                structure = SubLevelAssemblyHelper.assembleBlocks(level, anchor, positions,
                        new BoundingBox3i(anchor.getX(), anchor.getY(), anchor.getZ(), max.getX(), max.getY(), max.getZ()));
                if (structure == null || structure.getPlot().getBoundingBox().volume() != 8)
                    throw new AssertionError("Assembly lost the real eight-block structure");
                if (!level.getBlockState(anchor).isAir()) throw new AssertionError("Assembly did not transfer the original world blocks");
                physics.getPipeline().teleport(structure, new Vector3d(anchor.getX()+1, anchor.getY()+1, anchor.getZ()+1), new Quaterniond().rotateY(.35));
                startingY = structure.logicalPose().position().y();
                id = structure.getUniqueId();
                verifyInventory(structure);
                var settings = new java.util.Properties();
                settings.setProperty("world", server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString());
                settings.setProperty("structure", id.toString());
                try (var writer = java.nio.file.Files.newBufferedWriter(SCENE)) { settings.store(writer, "Disposable structure reload fixture"); }
                System.out.println("Assembled eight real blocks with a block entity using the native Rapier pipeline");
            } catch (Throwable cause) { failure.set(cause); }
        });
    }
    private void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (structure == null || failure.get() != null || playerCollisionVerified) return;
        try {
            int age = ++serverTicks;
            var physics = SubLevelContainer.getContainer(structure.getLevel()).physicsSystem();
            if (age == 8) physics.setPaused(false);
            if (age == 20) {
                physics.setPaused(true);
                if (java.lang.Math.abs(structure.logicalPose().position().y() - startingY) < .001)
                    throw new AssertionError("Native physics did not move the assembled rigid body");
                physicsMoved = true;
                System.out.println("Native Rapier simulation moved the real assembled rigid body");
                var bounds = structure.getPlot().getBoundingBox();
                var standing = structure.logicalPose().transformPosition(new net.minecraft.world.phys.Vec3(
                        bounds.minX() + .5, bounds.maxY() + 1.05, bounds.minZ() + .5));
                standingHeight = standing.y - .05;
                var player = structure.getLevel().getServer().getPlayerList().getPlayers().getFirst();
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                player.getAbilities().flying = false;
                player.setNoGravity(false);
                player.onUpdateAbilities();
                player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                player.teleportTo(standing.x, standing.y, standing.z);

            }
            if (age >= 50) {
                var player = structure.getLevel().getServer().getPlayerList().getPlayers().getFirst();
                boolean standing = java.lang.Math.abs(player.getY() - standingHeight) <= .2;
                boolean tracking = Sable.HELPER.getTrackingSubLevel(player) == structure;
                if (standing && tracking) {
                    playerCollisionVerified = true;
                    System.out.println("Verified player standing collision and sublevel tracking on actual assembled blocks");
                } else if (age >= 160) {
                    throw new AssertionError("Player did not collide with and track the assembled rigid body: feet=" + player.getY()
                            + ", expected=" + standingHeight + ", flying=" + player.getAbilities().flying + ", onGround=" + player.onGround()
                            + ", noGravity=" + player.isNoGravity() + ", tracking=" + tracking + ", velocity=" + player.getDeltaMovement());
                }
            }
        } catch (Throwable cause) { failure.set(cause); }
    }
    void verify(Minecraft client) {
        if (failure.get() != null) throw new AssertionError("Native structure validation failed", failure.get());
        if (!reloading && !playerCollisionVerified) throw new AssertionError("Player/structure collision was not verified");
        if (reloading && !restoredInventory) throw new AssertionError("Saved chest inventory was not verified");
        if (!physicsMoved || id == null) throw new AssertionError("Native assembly/physics checks did not complete");
        var container = SubLevelContainer.getContainer(client.level);
        var found = container.getAllSubLevels().stream().filter(level -> id.equals(level.getUniqueId())).findFirst()
                .orElseThrow(() -> new AssertionError("Client never received the actual assembled sublevel"));
        if (found.getPlot().getBoundingBox().volume() != 8 || found.getRenderData().getVisibleSectionCount() < 1)
            throw new AssertionError("Tracked client structure has no complete native mesh");
        if (reloading) {
            var worldBounds = found.boundingBox();
            var player = client.player;
            if (player.getX() < worldBounds.minX() - 1 || player.getX() > worldBounds.maxX() + 1
                    || player.getZ() < worldBounds.minZ() - 1 || player.getZ() > worldBounds.maxZ() + 1
                    || player.getY() < worldBounds.maxY() - .4 || player.getY() > worldBounds.maxY() + 2)
                throw new AssertionError("Reloaded player was not restored to the saved moving structure");
            System.out.println("Verified restored player position on the saved moving structure");
        }
        var bounds = found.getPlot().getBoundingBox();
        if (!found.getRenderData().isSectionCompiled(bounds.minX() >> 4, bounds.minY() >> 4, bounds.minZ() >> 4))
            throw new AssertionError("Client section has not compiled its actual block geometry");
        if (found.getRenderData() instanceof dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData chunked
                && chunked.allRenderSections().stream().noneMatch(section -> {
                    var draw = section.getSectionMesh().getSectionDraw(net.minecraft.client.renderer.chunk.ChunkSectionLayer.SOLID);
                    return draw != null && draw.indexCount() > 0;
                })) throw new AssertionError("Client native section mesh contains no solid block triangles");
        if (Boolean.getBoolean("sable.port.performanceCheck") && found.getRenderData() instanceof dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData measured)
            SableAllocationChecks.measureArenas(measured);
        System.out.println("Verified real sublevel tracking packets, client plot blocks and native section mesh");
    }
    private static void verifyInventory(ServerSubLevel sublevel) {
        var bounds = sublevel.getPlot().getBoundingBox();
        var chest = sublevel.getLevel().getBlockEntity(new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ()));
        if (!(chest instanceof net.minecraft.world.level.block.entity.ChestBlockEntity container)
                || !container.getItem(0).is(net.minecraft.world.item.Items.DIAMOND) || container.getItem(0).getCount() != 3)
            throw new AssertionError("Assembled chest lost its actual inventory data");
    }
}
