package dev.ryanhcode.sable.compatibility;

import com.mojang.blaze3d.opengl.GlProgram;
import dev.ryanhcode.sable.mixinterface.compatibility.iris.ExtendedShaderExtension;

public final class SableIrisCompat {
    private SableIrisCompat() {}
    public static void refreshModelMatrices(GlProgram program) {
        if (program instanceof ExtendedShaderExtension extension) extension.sable$refreshModelMatrices();
    }
}
