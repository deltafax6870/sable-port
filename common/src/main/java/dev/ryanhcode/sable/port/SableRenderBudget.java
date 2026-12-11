package dev.ryanhcode.sable.port;

/** Constructor-only budget for Sable-owned arenas; vanilla world renderers keep their native budgets. */
public final class SableRenderBudget implements AutoCloseable {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);
    private final boolean previous;
    private SableRenderBudget() { previous = ACTIVE.get(); ACTIVE.set(true); }
    public static SableRenderBudget open() { return new SableRenderBudget(); }
    public static boolean active() { return ACTIVE.get(); }
    @Override public void close() { if (previous) ACTIVE.set(true); else ACTIVE.remove(); }
}
