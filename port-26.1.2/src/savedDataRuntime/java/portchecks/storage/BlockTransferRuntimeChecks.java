package portchecks.storage;

import dev.ryanhcode.sable.api.physics.collider.SableCollisionContext;
import dev.ryanhcode.sable.physics.impl.SubLevelEntityCollisionContext;
import dev.ryanhcode.sable.port.SableBlockTransfer;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

final class BlockTransferRuntimeChecks {
    static void run(ServerLevel level, BiConsumer<Boolean, String> check) {
        BlockPos sourcePos = new BlockPos(8, level.getMinY() + 5, 8);
        BlockPos targetPos = sourcePos.offset(4, 0, 0);
        var chunk = level.getChunkAt(sourcePos);
        boolean capturing = level.captureBlockSnapshots;
        SableBlockTransfer.place(level, chunk, sourcePos, Blocks.CHEST.defaultBlockState(), null);
        var source = (ChestBlockEntity) level.getBlockEntity(sourcePos);
        source.clearContent();
        var named = source.saveWithFullMetadata(level.registryAccess());
        named.store("CustomName", net.minecraft.network.chat.ComponentSerialization.CODEC, Component.literal("Moved cargo"));
        source.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), named));
        source.setItem(0, new ItemStack(Items.DIAMOND, 17));
        var snapshot = source.saveWithFullMetadata(level.registryAccess());
        var original = snapshot.copy();
        int dropsBefore = level.getEntitiesOfClass(ItemEntity.class, new AABB(sourcePos).inflate(8)).size();
        SableBlockTransfer.place(level, chunk, targetPos, Blocks.CHEST.defaultBlockState(), snapshot);
        var target = (ChestBlockEntity) level.getBlockEntity(targetPos);
        check.accept(target != null && target.getItem(0).is(Items.DIAMOND) && target.getItem(0).getCount() == 17,
                "Native block-entity transfer must retain the inventory");
        check.accept(target.getName().getString().equals("Moved cargo"), "Native block-entity transfer must retain the custom name");
        check.accept(target.getBlockPos().equals(targetPos), "Block entity must use the destination coordinates");
        check.accept(snapshot.equals(original), "Transfer must not mutate the saved source payload");
        check.accept(source.getItem(0).getCount() == 17, "Copy must preserve source inventory until destination loading succeeds");
        SableBlockTransfer.clearSource(source);
        check.accept(source.isEmpty(), "Moved source inventory must clear before removal");
        chunk.setBlockState(sourcePos, Blocks.AIR.defaultBlockState(), SableBlockTransfer.FLAGS);
        check.accept(target.getItem(0).getCount() == 17, "Source removal must not clear destination cargo");
        check.accept(level.getEntitiesOfClass(ItemEntity.class, new AABB(sourcePos).inflate(8)).size() == dropsBefore,
                "Assembly removal must not drop a second copy of the inventory");
        check.accept(level.captureBlockSnapshots == capturing, "Assembly must not alter the world's snapshot-capture mode");
        SableBlockTransfer.place(level, chunk, sourcePos, Blocks.CHEST.defaultBlockState(), null);
        source = (ChestBlockEntity) level.getBlockEntity(sourcePos);
        source.setLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.Identifier.parse("minecraft:chests/simple_dungeon")));
        SableBlockTransfer.clearSource(source);
        check.accept(source.getLootTable() == null && source.isEmpty(), "Clearing a moved loot container must not generate new loot");
        chunk.setBlockState(sourcePos, Blocks.AIR.defaultBlockState(), SableBlockTransfer.FLAGS);
        var inventory = dev.ryanhcode.sable.port.SableItemCapabilities.get(level, targetPos, net.minecraft.core.Direction.UP);
        check.accept(inventory != null && inventory.getStackInSlot(0).getCount() == 17, "Native item capability must remain available to Create's inventory API");
        check.accept(inventory.extractItem(0, 5, true).getCount() == 5 && inventory.getStackInSlot(0).getCount() == 17,
                "Simulated native extraction must roll back its transaction");
        check.accept(inventory.extractItem(0, 5, false).getCount() == 5 && inventory.getStackInSlot(0).getCount() == 12,
                "Real native extraction must commit its transaction");
        check.accept(inventory.insertItem(0, new ItemStack(Items.DIAMOND, 5), true).isEmpty() && inventory.getStackInSlot(0).getCount() == 12,
                "Simulated native insertion must roll back its transaction");
        check.accept(inventory.insertItem(0, new ItemStack(Items.DIAMOND, 5), false).isEmpty() && inventory.getStackInSlot(0).getCount() == 17,
                "Real native insertion must commit its transaction");
        check.accept(dev.ryanhcode.sable.port.SableItemCapabilities.get(level, sourcePos, net.minecraft.core.Direction.UP) == null,
                "Missing native inventory capabilities must remain absent");
        SableBlockTransfer.clearSource(target);
        chunk.setBlockState(targetPos, Blocks.AIR.defaultBlockState(), SableBlockTransfer.FLAGS);

        var collision = SableCollisionContext.get();
        check.accept(!collision.getCollisionShape(Blocks.STONE.defaultBlockState(), level, sourcePos).isEmpty(),
                "Sable collision context must retrieve native block collision shapes");
        check.accept(!collision.alwaysCollideWithFluid() && !collision.isDescending() && collision.isAbove(Shapes.block(), sourcePos, true),
                "Sable collision flags must retain their old semantics");
        var stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        check.accept(stand != null, "Collision fixture entity must instantiate");
        var entityContext = new SubLevelEntityCollisionContext(stand);
        check.accept(!entityContext.isAbove(Shapes.block(), sourcePos, true) && !entityContext.isPlacement(),
                "Sub-level entity collision must retain its scaffolding override");
    }
}
