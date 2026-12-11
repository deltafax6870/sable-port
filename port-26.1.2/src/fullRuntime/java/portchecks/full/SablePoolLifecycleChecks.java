package portchecks.full;

import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Uses real native packs and a worker return after disposal, not substitute buffers. */
final class SablePoolLifecycleChecks {
    static void verify() {
        final Class<?> ownership;
        try { ownership=Class.forName("dev.ryanhcode.sable.port.ManagedSectionBufferPool"); }
        catch (ClassNotFoundException baseline) { return; }
        var pool=SectionBufferBuilderPool.allocate(2);
        try {
            ownership.getMethod("sable$markOwned").invoke(pool);
            var borrowed=pool.acquire();
            if(borrowed==null)throw new AssertionError("Native owned pool has no pack to borrow");
            var gate=new CountDownLatch(1);
            var failure=new AtomicReference<Throwable>();
            var worker=new Thread(()->{
                try { if(!gate.await(2,TimeUnit.SECONDS))throw new AssertionError("Worker return gate timed out");pool.release(borrowed); }
                catch(Throwable cause){failure.set(cause);}
            },"Sable isolated pool-return check");
            worker.start();
            try { ownership.getMethod("sable$closeOwned").invoke(pool); }
            finally { gate.countDown(); }
            worker.join(2000);
            if(worker.isAlive() || failure.get()!=null)throw new AssertionError("Worker did not safely return its borrowed pack",failure.get());
            if(pool.acquire()!=null || pool.getFreeBufferCount()!=0)throw new AssertionError("Disposed native pool retained packs");
            try { borrowed.buffer(ChunkSectionLayer.SOLID).build();throw new AssertionError("Returned native pack remained open"); }
            catch(IllegalStateException expected) {}
            ownership.getMethod("sable$closeOwned").invoke(pool);
            System.out.println("Verified native pool disposal, late worker return, pack closure and idempotent cleanup");
        }catch(ReflectiveOperationException|InterruptedException failure){throw new AssertionError("Owned native pool lifecycle failed",failure);}
    }
}
