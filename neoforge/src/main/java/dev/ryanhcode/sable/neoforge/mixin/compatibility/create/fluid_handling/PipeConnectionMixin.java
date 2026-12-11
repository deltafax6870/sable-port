package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.fluid_handling;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.simibubi.create.content.fluids.PipeConnection;
import dev.ryanhcode.sable.Sable;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PipeConnection.class)
public class PipeConnectionMixin {
    @WrapOperation(method = "isRenderEntityWithinDistance", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getNearestPlayer(DDDDZ)Lnet/minecraft/world/entity/player/Player;"))
    private static Player sable$worldSpaceRange(Level level, double x, double y, double z, double range, boolean ignoreCreative,
            Operation<Player> original) {
        var world = Sable.HELPER.projectOutOfSubLevel(level, new Vec3(x, y, z));
        return original.call(level, world.x, world.y, world.z, range, ignoreCreative);
    }
}
