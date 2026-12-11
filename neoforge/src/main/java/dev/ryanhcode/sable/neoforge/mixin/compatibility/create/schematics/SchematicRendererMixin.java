package dev.ryanhcode.sable.neoforge.mixin.compatibility.create.schematics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.schematics.client.SchematicRenderer;
import dev.ryanhcode.sable.neoforge.mixinterface.compatibility.create.schematics.SchematicLevelExtension;
import net.createmod.catnip.api.level.wrapper.SchematicLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.*;

/** Uses Create's native submit renderer for each posed child schematic, including block entities. */
@Mixin(SchematicRenderer.class)
public abstract class SchematicRendererMixin {
    @Shadow @Final private SchematicLevel schematic;
    @Unique private final List<sable$Child> sable$children = new ArrayList<>();

    @Inject(method = "rebuild", at = @At("TAIL"))
    private void sable$rebuildChildren(CallbackInfo ci) {
        sable$children.clear();
        for (var child : ((SchematicLevelExtension) schematic).sable$getSubLevels())
            sable$children.add(new sable$Child(child, new SchematicRenderer(child.level())));
    }

    @Inject(method = "submit", at = @At("TAIL"))
    private void sable$submitChildren(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        for (var entry : sable$children) {
            var child = entry.sublevel();
            pose.pushPose();
            try {
                pose.translate(child.position().x, child.position().y, child.position().z);
                pose.mulPose(new Quaternionf(child.orientation()));
                entry.renderer().submit(pose, collector, camera);
            } finally { pose.popPose(); }
        }
    }
    @Unique private record sable$Child(SchematicLevelExtension.SchematicSubLevel sublevel, SchematicRenderer renderer) {}
}
