package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.behaviour_compatibility.harvester_block_entity;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.actors.harvester.*;
import dev.ryanhcode.sable.neoforge.mixinhelper.compatibility.create.harvester.HarvesterLerpedSpeed;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Uses the native submitted blade model while retaining the sublevel's smoothed harvester angle. */
@Mixin(HarvesterRenderer.class)
public class HarvesterRendererMixin {
    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/actors/harvester/HarvesterRenderer;transform(Lnet/minecraft/world/level/block/state/BlockState;FFLcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void sable$smoothSpeed(BlockState state, float speed, float partialTick, PoseStack pose,
            Operation<Void> original, @Local HarvesterBlockEntity entity) {
        if (entity.getAnimatedSpeed() != 0) { original.call(state, speed, partialTick, pose); return; }
        var facing = state.getValue(HarvesterBlock.FACING);
        pose.translate(.5, .5, .5);
        pose.mulPose(new Quaternionf().rotationY(AngleHelper.rad(AngleHelper.horizontalAngle(facing))));
        pose.translate(-.5, -.5, -.5);
        pose.translate(0, .375, .5625);
        pose.mulPose(new Quaternionf().rotationAxis(AngleHelper.rad(-((HarvesterLerpedSpeed)entity).sable$getLerpedFloat().getValue(partialTick)), -1, 0, 0));
        pose.translate(0, -.375, -.5625);
    }
}
