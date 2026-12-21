package dev.leialoha.mods.sli.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SliClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue CLOUD_MOTION = BUILDER
            .translation("sli.configuration.cloudMotion")
            .define("cloudMotion", true);

    public static final ModConfigSpec.BooleanValue CLOUD_DUST = BUILDER
            .translation("sli.configuration.cloudDust")
            .define("cloudDust", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private SliClientConfig() {
    }
}
