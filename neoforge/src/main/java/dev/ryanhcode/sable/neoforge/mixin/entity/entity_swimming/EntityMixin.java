package dev.ryanhcode.sable.neoforge.mixin.entity.entity_swimming;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.*;

@Mixin(Entity.class)
public abstract class EntityMixin implements net.neoforged.neoforge.common.extensions.IEntityExtension {
    @Shadow public abstract Level level();
    @Shadow public abstract BlockPos blockPosition();
    @Shadow public abstract net.minecraft.world.phys.Vec3 position();
    @Override
    public boolean canStartSwimming() {
        final Level level = this.level();
        final BlockPos globalBlockPos = this.blockPosition();
        FluidType fluidType = level.getFluidState(globalBlockPos).getFluidType();

        if (fluidType == Fluids.EMPTY.getFluidType()) {
            final Iterable<SubLevel> intersecting = Sable.HELPER.getAllIntersecting(this.level(), new BoundingBox3d(globalBlockPos).expand(0.5));

            for (final SubLevel subLevel : intersecting) {
                final Pose3dc pose = subLevel.lastPose();

                final BlockPos localBlockPos = BlockPos.containing(pose.transformPositionInverse(this.position()));
                fluidType = level.getFluidState(localBlockPos).getFluidType();

                if (fluidType != Fluids.EMPTY.getFluidType()) {
                    break;
                }
            }
        }

        final FluidType feetFluid = fluidType;
        final Entity entity = (Entity) (Object) this;
        return entity.getFluidInteraction().isEyeInFluidMatching(entity,
                (self, eyeFluid, height) -> self.canSwimInFluidType(eyeFluid) && self.canSwimInFluidType(feetFluid));
    }

}
