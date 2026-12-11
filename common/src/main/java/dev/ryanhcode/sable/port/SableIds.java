package dev.ryanhcode.sable.port;

import net.minecraft.resources.Identifier;

/** Identifiers available before Sable's runtime services are initialized. */
public final class SableIds {
    public static final String MOD_ID = "sable";
    private SableIds() {}

    public static Identifier path(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
