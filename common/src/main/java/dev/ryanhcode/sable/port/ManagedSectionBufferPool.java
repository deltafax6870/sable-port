package dev.ryanhcode.sable.port;

/** Explicit ownership only for Sable's private native pool, never Minecraft's shared pool. */
public interface ManagedSectionBufferPool {
    void sable$markOwned();
    void sable$closeOwned();
}
