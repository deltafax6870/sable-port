package portchecks;

import dev.ryanhcode.sable.port.SableNbt;
import dev.ryanhcode.sable.util.SableNBTUtils;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.joml.Vector3d;
import java.util.UUID;

public final class SablePersistenceChecks {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    public static void main(String[] args) {
        CompoundTag position = new CompoundTag();
        position.putDouble("x", 12.5); position.putDouble("y", -7.25); position.putDouble("z", 1.75);
        CompoundTag orientation = new CompoundTag();
        orientation.putDouble("x", 0); orientation.putDouble("y", 0); orientation.putDouble("z", 0); orientation.putDouble("w", 1);
        CompoundTag rotation = new CompoundTag();
        rotation.putDouble("x", 1); rotation.putDouble("y", 2); rotation.putDouble("z", 3);
        CompoundTag legacy = new CompoundTag(); legacy.put("position", position); legacy.put("orientation", orientation); legacy.put("rotation_point", rotation);
        Pose3d decoded = SableNBTUtils.readPose3d(legacy);
        check(decoded.position().distance(new Vector3d(12.5, -7.25, 1.75)) < 1.0e-10, "Legacy position must decode");
        check(decoded.rotationPoint().distance(new Vector3d(1, 2, 3)) < 1.0e-10, "Legacy rotation point must decode");
        check(SableNBTUtils.writePose3d(decoded).equals(legacy), "Pose write must preserve legacy compound format");
        check(SableNBTUtils.readVector3d(new CompoundTag()).equals(new Vector3d()), "Missing vector components must retain legacy zero defaults");
        CompoundTag box = new CompoundTag(); box.putDouble("minX", -3); box.putDouble("maxX", 4);
        check(SableNBTUtils.readBoundingBox(box).minX() == -3 && SableNBTUtils.readBoundingBox(box).maxX() == 4, "Legacy bounds must decode");
        UUID uuid = UUID.fromString("00000000-0000-0000-0000-000000000123");
        SableNbt.putUuid(legacy, "uuid", uuid);
        check(SableNbt.uuid(legacy, "uuid").equals(uuid), "UUID format must round-trip");
        check(SableNbt.contains(legacy, "uuid", Tag.TAG_INT_ARRAY), "Typed NBT checks must match encoded UUID");
        CompoundTag anchor = SableNbt.writeBlockPos(new BlockPos(12, 64, -3));
        check(anchor.getIntOr("X", 0) == 12 && anchor.getIntOr("Y", 0) == 64 && anchor.getIntOr("Z", 0) == -3, "Legacy XYZ anchor must be retained");
        System.out.println("Sable legacy persistence compatibility checks passed");
    }
}
