package dev.ryanhcode.sable.mixinhelpers.block_outline_render;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.Objects;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** A view of the render camera in a plot's coordinate system. */
@ApiStatus.Internal
public class SubLevelCamera extends Camera {
    private @Nullable Camera renderCamera;
    private final Quaterniond inverseOrientation = new Quaterniond();
    private final Quaternionf localRotation = new Quaternionf();
    private final Quaternionf scratchRotation = new Quaternionf();
    private final Vector3f rotationYXZ = new Vector3f();
    private final Vector3f forward = new Vector3f(0, 0, -1);
    private final Vector3f up = new Vector3f(0, 1, 0);
    private final Vector3f left = new Vector3f(-1, 0, 0);
    private final BlockPos.MutableBlockPos localBlockPosition = new BlockPos.MutableBlockPos();
    private Vec3 localPosition = Vec3.ZERO;

    public void setCamera(final Camera renderCamera) {
        this.renderCamera = Objects.requireNonNull(renderCamera);
    }

    public void setPose(@Nullable final Pose3dc pose) {
        final Camera camera = Objects.requireNonNull(this.renderCamera, "No render camera assigned");
        if (pose != null) {
            this.localPosition = pose.transformPositionInverse(camera.position());
            // Transform global camera axes by the inverse plot rotation, in that order.
            pose.orientation().invert(this.inverseOrientation);
            this.localRotation.set(this.inverseOrientation).mul(camera.rotation());
        } else {
            this.localPosition = camera.position();
            this.localRotation.set(camera.rotation());
        }
        this.localBlockPosition.set(this.localPosition.x, this.localPosition.y, this.localPosition.z);
        this.localRotation.getEulerAnglesYXZ(this.rotationYXZ);
        this.localRotation.transform(new Vector3f(0, 0, -1), this.forward);
        this.localRotation.transform(new Vector3f(0, 1, 0), this.up);
        this.localRotation.transform(new Vector3f(-1, 0, 0), this.left);
    }

    public void clear() {
        this.renderCamera = null;
        this.localPosition = Vec3.ZERO;
        this.localBlockPosition.set(0, 0, 0);
        this.localRotation.identity();
        this.rotationYXZ.zero();
        this.forward.set(0, 0, -1); this.up.set(0, 1, 0); this.left.set(-1, 0, 0);
    }

    @Override public Vec3 position() { return this.localPosition; }
    @Override public BlockPos blockPosition() { return this.localBlockPosition; }
    @Override public float xRot() { return (float) -Math.toDegrees(this.rotationYXZ.x); }
    @Override public float yRot() { return (float) (180.0 - Math.toDegrees(this.rotationYXZ.y)); }
    @Override public float getRoll() { return (float) -Math.toDegrees(this.rotationYXZ.z); }
    @Override public Quaternionf rotation() { return this.localRotation; }
    @Override public Vector3fc forwardVector() { return this.forward; }
    @Override public Vector3fc upVector() { return this.up; }
    @Override public Vector3fc leftVector() { return this.left; }
    @Override public @Nullable Entity entity() { return this.renderCamera == null ? null : this.renderCamera.entity(); }
    @Override public boolean isInitialized() { return this.renderCamera != null && this.renderCamera.isInitialized(); }
    @Override public boolean isDetached() { return this.renderCamera != null && this.renderCamera.isDetached(); }
    @Override public float getFov() { return this.renderCamera == null ? super.getFov() : this.renderCamera.getFov(); }

    @Override
    public Matrix4f getViewRotationMatrix(final Matrix4f dest) {
        return dest.rotation(this.localRotation.conjugate(this.scratchRotation));
    }

    @Override
    public Matrix4f getViewRotationProjectionMatrix(final Matrix4f dest) {
        final Camera camera = Objects.requireNonNull(this.renderCamera, "No render camera assigned");
        // Recover P from the render camera's P*V, then apply this camera's local V.
        camera.getViewRotationProjectionMatrix(dest);
        dest.rotate(camera.rotation());
        return dest.rotate(this.localRotation.conjugate(this.scratchRotation));
    }

    @Override public NearPlane getNearPlane(final float fov) { return Objects.requireNonNull(this.renderCamera).getNearPlane(fov); }
    @Override public FogType getFluidInCamera() { return this.renderCamera == null ? FogType.NONE : this.renderCamera.getFluidInCamera(); }
    @Override public float getCameraEntityPartialTicks(final DeltaTracker tracker) { return Objects.requireNonNull(this.renderCamera).getCameraEntityPartialTicks(tracker); }
    @Override public void reset() { this.clear(); }
    public @Nullable Camera getRenderCamera() { return this.renderCamera; }
}
