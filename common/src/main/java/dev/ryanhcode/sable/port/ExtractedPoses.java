package dev.ryanhcode.sable.port;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;

/** Frame-local transform snapshots; render-state identities never alias through equals(). */
public final class ExtractedPoses<T> {
    private final IdentityHashMap<T, PoseStack.Pose> poses = new IdentityHashMap<>();

    public void clear() { poses.clear(); }
    public void put(T state, PoseStack.Pose pose) { poses.put(state, pose.copy()); }

    public void submit(T state, PoseStack stack, Runnable draw) {
        PoseStack.Pose extracted = poses.get(state);
        if (extracted == null) {
            draw.run();
            return;
        }
        stack.pushPose();
        try {
            stack.last().set(extracted);
            draw.run();
        } finally {
            stack.popPose();
        }
    }
}
