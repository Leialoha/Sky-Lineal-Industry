package dev.leialoha.mods.sli;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SliServerConfig {
    public static final int DEFAULT_SKY_HEIGHT = 192;
    public static final int DEFAULT_BLOCK_LIMIT = 8;
    public static final int DEFAULT_COLUMN_LOAD = 64;

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue SKY_HEIGHT = BUILDER
            .translation("sli.configuration.skyHeight")
            .defineInRange("skyHeight", DEFAULT_SKY_HEIGHT, -2048, 4096);

    public static final ModConfigSpec.IntValue BLOCK_LIMIT = BUILDER
            .translation("sli.configuration.cloudBlockLimit")
            .defineInRange("cloudBlockLimit", DEFAULT_BLOCK_LIMIT, 0, 20);

    public static final ModConfigSpec.IntValue COLUMN_LOAD = BUILDER
            .translation("sli.configuration.cloudColumnLoad")
            .defineInRange("cloudColumnLoad", DEFAULT_COLUMN_LOAD, 1, 4096);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private SliServerConfig() {
    }

    public static int skyHeight() {
        return SPEC.isLoaded() ? SKY_HEIGHT.getAsInt() : DEFAULT_SKY_HEIGHT;
    }

    public static int blockLimit() {
        return SPEC.isLoaded() ? BLOCK_LIMIT.getAsInt() : DEFAULT_BLOCK_LIMIT;
    }

    public static int columnLoad() {
        return SPEC.isLoaded() ? COLUMN_LOAD.getAsInt() : DEFAULT_COLUMN_LOAD;
    }
}
