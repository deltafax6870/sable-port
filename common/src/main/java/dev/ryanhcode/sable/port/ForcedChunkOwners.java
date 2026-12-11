package dev.ryanhcode.sable.port;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongConsumer;

/** Tracks individual sublevel owners while sharing one native ticket per chunk. */
public final class ForcedChunkOwners {
    private final Long2ObjectOpenHashMap<Map<UUID, Long>> ownersByChunk = new Long2ObjectOpenHashMap<>();

    public void touch(long chunk, UUID owner, long tick, LongConsumer activate) {
        Map<UUID, Long> owners = ownersByChunk.get(chunk);
        if (owners == null) {
            owners = new HashMap<>();
            owners.put(owner, tick);
            ownersByChunk.put(chunk, owners);
            try {
                activate.accept(chunk);
            } catch (RuntimeException | Error failure) {
                ownersByChunk.remove(chunk);
                throw failure;
            }
        } else {
            owners.put(owner, tick);
        }
    }

    public void expire(long tick, LongConsumer release) {
        var released = new it.unimi.dsi.fastutil.longs.LongArrayList();
        var chunks = ownersByChunk.long2ObjectEntrySet().iterator();
        while (chunks.hasNext()) {
            var chunk = chunks.next();
            Iterator<Long> timestamps = chunk.getValue().values().iterator();
            while (timestamps.hasNext()) if (timestamps.next() < tick - 20) timestamps.remove();
            if (chunk.getValue().isEmpty()) {
                released.add(chunk.getLongKey());
                chunks.remove();
            }
        }
        // A release callback may load another chunk and re-enter touch(). Avoid
        // mutating the map during iteration or removing a newly reacquired ticket.
        for (long key : released) if (!ownersByChunk.containsKey(key)) release.accept(key);
    }
}
