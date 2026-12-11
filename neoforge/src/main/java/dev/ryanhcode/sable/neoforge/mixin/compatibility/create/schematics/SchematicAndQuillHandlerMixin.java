package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.schematics;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.AllSpecialTextures;
import com.simibubi.create.content.schematics.client.SchematicAndQuillHandler;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.createmod.catnip.api.client.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SchematicAndQuillHandler.class)
public abstract class SchematicAndQuillHandlerMixin {

    @Shadow
    public BlockPos firstPos;

    @Shadow
    protected abstract AABB getCurrentSelectionBox();

    @org.spongepowered.asm.mixin.Unique
    private Outliner sable$outliner() { return Outliner.getInstance(); }

    @org.spongepowered.asm.mixin.Unique private final Object sable$outlineSlot = new Object();

    @Shadow
    public BlockPos secondPos;

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;containing(Lnet/minecraft/core/Position;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos sable$containing(Position position) {
        if (this.firstPos != null) {
            final SubLevel subLevel = Sable.HELPER.getContainingClient(this.firstPos);

            if (subLevel != null) {
                position = subLevel.logicalPose().transformPositionInverse(new Vec3(position.x(), position.y(), position.z()));
            }
        }

        return BlockPos.containing(position);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/BlockHitResult;getBlockPos()Lnet/minecraft/core/BlockPos;"))
    public BlockPos sable$preventMovingSelectedOutOfPlot(final BlockHitResult instance, final Operation<BlockPos> original) {
        if (this.firstPos != null) { //check sublevel and keep us in the plot
            final SubLevel selectedSublevel = Sable.HELPER.getContainingClient(this.firstPos);

            Vec3 loc = instance.getBlockPos().getCenter();
            final SubLevel hitSublevel = Sable.HELPER.getContainingClient(loc);
            if (hitSublevel != selectedSublevel) {
                if (hitSublevel != null) {
                    loc = hitSublevel.logicalPose().transformPosition(loc);
                }

                if (selectedSublevel != null) {
                    loc = selectedSublevel.logicalPose().transformPositionInverse(loc);
                }
            }

            return BlockPos.containing(loc);
        }


        return original.call(instance);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void sable$renderSubLevelBoxes(final CallbackInfo ci) {

        final ClientLevel level = Minecraft.getInstance().level;
        final ClientSubLevelContainer container = SubLevelContainer.getContainer(level);

        final ActiveSableCompanion helper = Sable.HELPER;
        if (this.firstPos != null && container.inBounds(this.firstPos) &&
                helper.getContaining(level, this.firstPos) == null) {
            this.firstPos = null;
        }

        if (this.secondPos != null && container.inBounds(this.secondPos) &&
                helper.getContaining(level, this.secondPos) == null) {
            this.secondPos = null;
        }

        final AABB currentSelectionBox = this.getCurrentSelectionBox();

        if (currentSelectionBox != null) {
            final BoundingBox3d bounds = new BoundingBox3d(currentSelectionBox);

            final SubLevel containingSubLevel = helper.getContainingClient(bounds.center(new Vector3d()));
            if (containingSubLevel != null) {
                bounds.transform(containingSubLevel.logicalPose(), bounds);
            }

            final Iterable<SubLevel> intersecting = helper.getAllIntersecting(level, bounds);

            for (final SubLevel subLevel : intersecting) {
                if (subLevel == containingSubLevel) continue;

                final BoundingBox3ic plotBounds = subLevel.getPlot().getBoundingBox();

                this.sable$outliner().chaseAABB(this.sable$outlineSlot.hashCode() + " sub_level " + subLevel.getUniqueId(), plotBounds.toAABB())
                        .colored(0x86a4e3)
                        .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                        .lineWidth(1 / 16f);
            }
        }
    }
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "submit")
    private void sable$submitPosedSelection(com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.SubmitNodeCollector collector,
            net.minecraft.client.renderer.state.level.CameraRenderState camera, Operation<Void> original) {
        var sublevel = this.firstPos == null ? null : Sable.HELPER.getContainingClient(this.firstPos);
        if (sublevel == null) { original.call(pose, collector, camera); return; }
        var render = sublevel.renderPose();
        var origin = this.firstPos;
        var world = render.transformPosition(Vec3.atLowerCornerOf(origin));
        pose.pushPose();
        try {
            pose.translate(world.x - camera.pos.x, world.y - camera.pos.y, world.z - camera.pos.z);
            pose.mulPose(new org.joml.Quaternionf(render.orientation()));
            pose.translate(camera.pos.x - origin.getX(), camera.pos.y - origin.getY(), camera.pos.z - origin.getZ());
            original.call(pose, collector, camera);
        } finally { pose.popPose(); }
    }
}
