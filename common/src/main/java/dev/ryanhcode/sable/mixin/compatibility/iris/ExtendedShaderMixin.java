package dev.ryanhcode.sable.mixin.compatibility.iris;

import dev.ryanhcode.sable.mixinterface.compatibility.iris.ExtendedShaderExtension;
import foundry.veil.port.NativeUniformState;
import net.irisshaders.iris.pipeline.programs.ExtendedShader;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.*;
import static org.lwjgl.opengl.GL41C.*;

@Mixin(ExtendedShader.class)
public abstract class ExtendedShaderMixin implements ExtendedShaderExtension {
    @Shadow @Final private int modelViewInverse;
    @Shadow @Final private int normalMat;
    @Override public void sable$refreshModelMatrices() {
        var view = NativeUniformState.dynamic().modelView();
        int program = ((ExtendedShader)(Object)this).getProgramId();
        if (this.modelViewInverse >= 0)
            glProgramUniformMatrix4fv(program, this.modelViewInverse, false, new Matrix4f(view).invert().get(new float[16]));
        if (this.normalMat >= 0)
            glProgramUniformMatrix3fv(program, this.normalMat, false, new Matrix3f(view).invert().transpose().get(new float[9]));
    }
}
