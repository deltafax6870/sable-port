package dev.ryanhcode.sable.render.dynamic_shade;

import org.jetbrains.annotations.ApiStatus;

/**
 * Replaces the flag that upstream kept on {@code ModelBlockRenderer.Cache} — that inner cache
 * class (and its {@code CACHE} thread-local) was removed in the 26.1.2 renderer, so the
 * "currently compiling a sub-level section" marker lives here instead.
 */
@ApiStatus.Internal
public final class SableDynamicShadingContext {

    private static final ThreadLocal<Boolean> ON_SUB_LEVEL = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private SableDynamicShadingContext() {
    }

    public static void setOnSubLevel(final boolean onSubLevel) {
        ON_SUB_LEVEL.set(onSubLevel);
    }

    public static boolean isOnSubLevel() {
        return ON_SUB_LEVEL.get();
    }
}
