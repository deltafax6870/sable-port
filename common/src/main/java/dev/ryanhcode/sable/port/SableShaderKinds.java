package dev.ryanhcode.sable.port;

import foundry.veil.api.client.render.shader.processor.ShaderPreProcessor;

/** Native pipeline identities and the actual dynamic sublevel programs derived from them. */
public final class SableShaderKinds {
    private SableShaderKinds() {}
    public static boolean block(ShaderPreProcessor.Context context) {
        if (context instanceof ShaderPreProcessor.VeilContext veil)
            return veil.isDynamic() && veil.name() != null && veil.name().getNamespace().equals("sable")
                    && veil.name().getPath().startsWith("dynamic_sublevel/");
        if (!(context instanceof ShaderPreProcessor.MinecraftContext nativeContext)) return false;
        String name = nativeContext.shaderInstance();
        int separator = name.indexOf(':');
        if (separator >= 0) name = name.substring(separator + 1);
        return switch (name) {
            case "pipeline/solid_terrain", "pipeline/cutout_terrain", "pipeline/translucent_terrain",
                    "pipeline/solid_block", "pipeline/cutout_block", "pipeline/translucent_block" -> true;
            default -> false;
        };
    }
    public static boolean translucent(ShaderPreProcessor.Context context) {
        if (context instanceof ShaderPreProcessor.MinecraftContext nativeContext)
            return nativeContext.shaderInstance().endsWith("pipeline/translucent_terrain")
                    || nativeContext.shaderInstance().endsWith("pipeline/translucent_block");
        return block(context);
    }
}
