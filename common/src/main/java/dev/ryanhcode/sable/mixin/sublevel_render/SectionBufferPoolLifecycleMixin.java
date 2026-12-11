package dev.ryanhcode.sable.mixin.sublevel_render;

import dev.ryanhcode.sable.port.ManagedSectionBufferPool;
import net.minecraft.client.renderer.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.concurrent.ArrayBlockingQueue;

/** Borrowed packs are closed only when returned by their workers after disposal. */
@Mixin(SectionBufferBuilderPool.class)
public abstract class SectionBufferPoolLifecycleMixin implements ManagedSectionBufferPool {
    @Shadow @Final private ArrayBlockingQueue<SectionBufferBuilderPack> freeBuffers;
    @Unique private boolean sable$owned;
    @Unique private volatile boolean sable$closed;
    @Override public void sable$markOwned() { sable$owned = true; }
    @Override public void sable$closeOwned() {
        if (!sable$owned || sable$closed) return;
        sable$closed = true;
        SectionBufferBuilderPack pack;
        while ((pack = freeBuffers.poll()) != null) pack.close();
    }
    @Inject(method = "acquire", at = @At("HEAD"), cancellable = true)
    private void sable$noBorrowAfterClose(CallbackInfoReturnable<SectionBufferBuilderPack> cir) {
        if (sable$closed) cir.setReturnValue(null);
    }
    @Inject(method = "release", at = @At("HEAD"), cancellable = true)
    private void sable$closeReturnedPack(SectionBufferBuilderPack pack, CallbackInfo ci) {
        if (sable$closed) { pack.close(); ci.cancel(); }
    }
    @Inject(method = "release", at = @At("TAIL"))
    private void sable$closeRacingReturn(SectionBufferBuilderPack pack, CallbackInfo ci) {
        if (sable$closed && freeBuffers.remove(pack)) pack.close();
    }
}
