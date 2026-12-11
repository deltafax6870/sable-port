package dev.ryanhcode.sable.port;

import java.util.*;
import net.minecraft.client.renderer.rendertype.RenderType;

/** Native extension layers retain their render type without locking or allocating during quad collection. */
public final class SableCustomLayers {
    private record Snapshot(Set<RenderType> lookup, List<RenderType> ordered) {}
    private static volatile Snapshot layers = new Snapshot(Set.of(), List.of());
    private SableCustomLayers() {}
    public static synchronized void register(RenderType type) {
        var copy = new LinkedHashSet<>(layers.ordered());
        copy.add(Objects.requireNonNull(type));
        layers = new Snapshot(Collections.unmodifiableSet(copy), List.copyOf(copy));
    }
    public static List<RenderType> types() { return layers.ordered(); }
    public static boolean contains(RenderType type) { return layers.lookup().contains(type); }
}
