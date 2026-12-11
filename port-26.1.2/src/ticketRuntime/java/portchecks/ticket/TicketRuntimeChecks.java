package portchecks.ticket;

import dev.ryanhcode.sable.port.ForcedChunkOwners;
import dev.ryanhcode.sable.port.SableTicketTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Mod("sable")
public final class TicketRuntimeChecks {
    public TicketRuntimeChecks(IEventBus bus) {
        SableTicketTypes.TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(TicketRuntimeChecks::started);
    }
    private static void check(boolean pass, String message) { if (!pass) throw new AssertionError(message); }
    private static void started(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            var level = server.overworld(); var cache = level.getChunkSource();
            var storage = level.getDataStorage().computeIfAbsent(TicketStorage.TYPE);
            var type = SableTicketTypes.SUBLEVEL.get();
            check(BuiltInRegistries.TICKET_TYPE.getKey(type).equals(Identifier.parse("sable:sub_level_loaded")), "Ticket type did not register");
            check(type.doesLoad() && type.doesSimulate() && type.shouldKeepDimensionActive() && !type.persist(), "Ticket flags changed");
            int radius = ChunkLevel.byStatus(FullChunkStatus.FULL) - ChunkLevel.byStatus(FullChunkStatus.ENTITY_TICKING);
            long chunk = new ChunkPos(19, -13).pack();
            var a = UUID.fromString("00000000-0000-0000-0000-000000000001");
            var b = UUID.fromString("00000000-0000-0000-0000-000000000002");
            var owners = new ForcedChunkOwners();
            java.util.function.LongConsumer activate = key -> cache.addTicketWithRadius(type, ChunkPos.unpack(key), radius);
            java.util.function.LongConsumer release = key -> cache.removeTicketWithRadius(type, ChunkPos.unpack(key), radius);
            owners.touch(chunk, a, 0, activate); owners.touch(chunk, b, 10, activate);
            check(storage.getTickets(chunk).stream().filter(t -> t.getType() == type).count() == 1, "Chunk must have one shared ticket");
            check(storage.getTickets(chunk).stream().filter(t -> t.getType() == type).allMatch(t -> t.getTicketLevel() == ChunkLevel.byStatus(FullChunkStatus.ENTITY_TICKING)), "Ticket must load entity-ticking chunks");
            owners.expire(21, release);
            check(storage.getTickets(chunk).stream().anyMatch(t -> t.getType() == type), "Second owner must keep ticket active");
            owners.expire(31, release);
            check(storage.getTickets(chunk).stream().noneMatch(t -> t.getType() == type), "Last expired owner must release ticket");
            Files.writeString(Path.of("ticket-checks-passed.txt"), "Native shared ticket registration, ownership, and expiration checks passed\n");
        } catch (Exception error) { throw new IllegalStateException(error); }
        finally { server.execute(() -> server.halt(false)); }
    }
}
