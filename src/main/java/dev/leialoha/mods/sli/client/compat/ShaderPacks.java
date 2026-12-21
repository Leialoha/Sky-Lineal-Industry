package dev.leialoha.mods.sli.client.compat;

import dev.leialoha.mods.sli.client.compat.iris.IrisCompat;
import dev.leialoha.mods.sli.compat.SliFeatures;

public final class ShaderPacks {
    private ShaderPacks() {
    }

    public static boolean inUse() {
        return SliFeatures.iris() && IrisCompat.isShaderPackInUse();
    }

    public static boolean renderingShadowPass() {
        return SliFeatures.iris() && IrisCompat.isRenderingShadowPass();
    }
}
