package dev.ryanhcode.sable.mixin.world_border;

import dev.ryanhcode.sable.mixinterface.world_border.WorldBorderExtension;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class ClientLevelMixin {

    @Shadow(remap = false) public abstract WorldBorder getWorldBorder();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void sable$initializeWorldBorder(final CallbackInfo ci) {
        ((WorldBorderExtension) this.getWorldBorder()).sable$setLevel((Level) (Object) this);
    }

}
