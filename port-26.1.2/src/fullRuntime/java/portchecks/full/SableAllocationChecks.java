package portchecks.full;

import java.lang.management.ManagementFactory;
import net.minecraft.client.Minecraft;

/** Measures actual native entity extraction on the render thread in the disposable world. */
final class SableAllocationChecks {
    static void verify(Minecraft client) {
        var bean = ManagementFactory.getThreadMXBean();
        if (!(bean instanceof com.sun.management.ThreadMXBean memory) || !memory.isThreadAllocatedMemorySupported())
            throw new AssertionError("Allocation measurement is unavailable");
        memory.setThreadAllocatedMemoryEnabled(true);
        if (!dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(client.level).getAllSubLevels().isEmpty())
            throw new AssertionError("Unposed allocation baseline needs an empty sublevel container");
        for (int i=0;i<2000;i++) client.getEntityRenderDispatcher().extractEntity(client.player,.5F);
        long thread = Thread.currentThread().threadId();
        long start = memory.getThreadAllocatedBytes(thread);
        int samples=5000;
        for (int i=0;i<samples;i++) client.getEntityRenderDispatcher().extractEntity(client.player,.5F);
        long bytes=memory.getThreadAllocatedBytes(thread)-start;
        System.out.println("Measured actual entity extraction: samples="+samples+", allocatedBytes="+bytes+", bytesPerExtraction="+(bytes/samples));
    }
    static void measureArenas(dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData data) {
        try {
            var owner=data.getClass();
            var field=owner.getDeclaredField("sectionRenderDispatcher");field.setAccessible(true);
            var dispatcher=field.get(data);
            var arenas=dispatcher.getClass().getDeclaredField("chunkUberBuffers");arenas.setAccessible(true);
            long total=0;
            for(var layer:((java.util.Map<?,?>)arenas.get(dispatcher)).values()) {
                var record=layer.getClass();
                for(String name:new String[]{"vertexBuffer","indexBuffer"}) {
                    var member=record.getDeclaredField(name);member.setAccessible(true);var arena=member.get(layer);if(arena==null)continue;
                    var nodes=arena.getClass().getDeclaredField("nodes");nodes.setAccessible(true);
                    for(Object entry:(java.util.List<?>)nodes.get(arena)) {
                        var heap=((com.mojang.datafixers.util.Pair<?,?>)entry).getSecond();
                        var buffer=heap.getClass().getDeclaredField("gpuBuffer");buffer.setAccessible(true);
                        total+=((com.mojang.blaze3d.buffers.GpuBuffer)buffer.get(heap)).size();
                    }
                }
            }
            System.out.println("Measured actual Sable section GPU arena reservation bytes="+total);
        }catch(ReflectiveOperationException failure){throw new AssertionError("Cannot measure the actual native arenas",failure);}
    }
}
