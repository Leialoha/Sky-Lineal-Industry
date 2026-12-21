package dev.leialoha.mods.sli.client.compat.iris;

import net.irisshaders.iris.api.v0.IrisApi;

public final class IrisCompat {
    private IrisCompat() {
    }

    public static boolean isShaderPackInUse() {
        return IrisApi.getInstance().isShaderPackInUse();
    }

    public static boolean isRenderingShadowPass() {
        return IrisApi.getInstance().isRenderingShadowPass();
    }
}
