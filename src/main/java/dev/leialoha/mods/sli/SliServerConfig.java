package dev.leialoha.mods.sli;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SliServerConfig {
    public static final int DEFAULT_SKY_HEIGHT = 192;
    public static final int DEFAULT_BLOCK_LIMIT = 8;
    public static final int DEFAULT_COLUMN_LOAD = 64;
    public static final int DEFAULT_MAX_REACH = 15;
    public static final int DEFAULT_STONE_STRENGTH = 36;
    public static final int DEFAULT_SLAB_STRENGTH = 16;
    public static final int DEFAULT_LOG_STRENGTH = 48;
    public static final int DEFAULT_FENCE_STRENGTH = 24;
    public static final int DEFAULT_STONE_HANG = 8;
    public static final int DEFAULT_LOG_HANG = 48;
    public static final int DEFAULT_FENCE_HANG = 24;
    public static final int DEFAULT_CHAIN_HANG = 128;
    public static final int DEFAULT_STONE_DROP = 1;
    public static final int DEFAULT_LOG_DROP = 4;
    public static final int DEFAULT_FENCE_DROP = 4;
    public static final int DEFAULT_CHAIN_DROP = 16;
    public static final int DEFAULT_WARNING_TICKS = 40;
    public static final int DEFAULT_DIRT_STRENGTH = 2;
    public static final int DEFAULT_PLANK_STRENGTH = 32;
    public static final int DEFAULT_METAL_STRENGTH = 180;
    public static final int DEFAULT_PLANK_HANG = 16;
    public static final int DEFAULT_METAL_HANG = 96;
    public static final int DEFAULT_PLANK_DROP = 2;
    public static final int DEFAULT_METAL_DROP = 4;
    public static final boolean DEFAULT_DEBRIS_DAMAGE = true;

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

    public static final ModConfigSpec.IntValue STONE_STRENGTH = BUILDER
            .translation("sli.configuration.stoneStrength")
            .defineInRange("stoneStrength", DEFAULT_STONE_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue SLAB_STRENGTH = BUILDER
            .translation("sli.configuration.slabStrength")
            .defineInRange("slabStrength", DEFAULT_SLAB_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue LOG_STRENGTH = BUILDER
            .translation("sli.configuration.logStrength")
            .defineInRange("logStrength", DEFAULT_LOG_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue FENCE_STRENGTH = BUILDER
            .translation("sli.configuration.fenceStrength")
            .defineInRange("fenceStrength", DEFAULT_FENCE_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue STONE_HANG = BUILDER
            .translation("sli.configuration.stoneHang")
            .defineInRange("stoneHang", DEFAULT_STONE_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue LOG_HANG = BUILDER
            .translation("sli.configuration.logHang")
            .defineInRange("logHang", DEFAULT_LOG_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue FENCE_HANG = BUILDER
            .translation("sli.configuration.fenceHang")
            .defineInRange("fenceHang", DEFAULT_FENCE_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue CHAIN_HANG = BUILDER
            .translation("sli.configuration.chainHang")
            .defineInRange("chainHang", DEFAULT_CHAIN_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue STONE_DROP = BUILDER
            .translation("sli.configuration.stoneDrop")
            .defineInRange("stoneDrop", DEFAULT_STONE_DROP, 0, 64);

    public static final ModConfigSpec.IntValue LOG_DROP = BUILDER
            .translation("sli.configuration.logDrop")
            .defineInRange("logDrop", DEFAULT_LOG_DROP, 0, 64);

    public static final ModConfigSpec.IntValue FENCE_DROP = BUILDER
            .translation("sli.configuration.fenceDrop")
            .defineInRange("fenceDrop", DEFAULT_FENCE_DROP, 0, 64);

    public static final ModConfigSpec.IntValue CHAIN_DROP = BUILDER
            .translation("sli.configuration.chainDrop")
            .defineInRange("chainDrop", DEFAULT_CHAIN_DROP, 0, 64);

    public static final ModConfigSpec.IntValue WARNING_TICKS = BUILDER
            .translation("sli.configuration.warningTicks")
            .defineInRange("warningTicks", DEFAULT_WARNING_TICKS, 0, 1200);

    public static final ModConfigSpec.IntValue MAX_REACH = BUILDER
            .translation("sli.configuration.maxReach")
            .defineInRange("maxReach", DEFAULT_MAX_REACH, 0, 64);

    public static final ModConfigSpec.IntValue DIRT_STRENGTH = BUILDER
            .translation("sli.configuration.dirtStrength")
            .defineInRange("dirtStrength", DEFAULT_DIRT_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue PLANK_STRENGTH = BUILDER
            .translation("sli.configuration.plankStrength")
            .defineInRange("plankStrength", DEFAULT_PLANK_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue METAL_STRENGTH = BUILDER
            .translation("sli.configuration.metalStrength")
            .defineInRange("metalStrength", DEFAULT_METAL_STRENGTH, 0, 4096);

    public static final ModConfigSpec.IntValue PLANK_HANG = BUILDER
            .translation("sli.configuration.plankHang")
            .defineInRange("plankHang", DEFAULT_PLANK_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue METAL_HANG = BUILDER
            .translation("sli.configuration.metalHang")
            .defineInRange("metalHang", DEFAULT_METAL_HANG, 0, 4096);

    public static final ModConfigSpec.IntValue PLANK_DROP = BUILDER
            .translation("sli.configuration.plankDrop")
            .defineInRange("plankDrop", DEFAULT_PLANK_DROP, 0, 64);

    public static final ModConfigSpec.IntValue METAL_DROP = BUILDER
            .translation("sli.configuration.metalDrop")
            .defineInRange("metalDrop", DEFAULT_METAL_DROP, 0, 64);

    public static final ModConfigSpec.BooleanValue DEBRIS_DAMAGE = BUILDER
            .translation("sli.configuration.debrisDamage")
            .define("debrisDamage", DEFAULT_DEBRIS_DAMAGE);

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

    public static int stoneStrength() {
        return SPEC.isLoaded() ? STONE_STRENGTH.getAsInt() : DEFAULT_STONE_STRENGTH;
    }

    public static int slabStrength() {
        return SPEC.isLoaded() ? SLAB_STRENGTH.getAsInt() : DEFAULT_SLAB_STRENGTH;
    }

    public static int logStrength() {
        return SPEC.isLoaded() ? LOG_STRENGTH.getAsInt() : DEFAULT_LOG_STRENGTH;
    }

    public static int fenceStrength() {
        return SPEC.isLoaded() ? FENCE_STRENGTH.getAsInt() : DEFAULT_FENCE_STRENGTH;
    }

    public static int stoneHang() {
        return SPEC.isLoaded() ? STONE_HANG.getAsInt() : DEFAULT_STONE_HANG;
    }

    public static int logHang() {
        return SPEC.isLoaded() ? LOG_HANG.getAsInt() : DEFAULT_LOG_HANG;
    }

    public static int fenceHang() {
        return SPEC.isLoaded() ? FENCE_HANG.getAsInt() : DEFAULT_FENCE_HANG;
    }

    public static int chainHang() {
        return SPEC.isLoaded() ? CHAIN_HANG.getAsInt() : DEFAULT_CHAIN_HANG;
    }

    public static int stoneDrop() {
        return SPEC.isLoaded() ? STONE_DROP.getAsInt() : DEFAULT_STONE_DROP;
    }

    public static int logDrop() {
        return SPEC.isLoaded() ? LOG_DROP.getAsInt() : DEFAULT_LOG_DROP;
    }

    public static int fenceDrop() {
        return SPEC.isLoaded() ? FENCE_DROP.getAsInt() : DEFAULT_FENCE_DROP;
    }

    public static int chainDrop() {
        return SPEC.isLoaded() ? CHAIN_DROP.getAsInt() : DEFAULT_CHAIN_DROP;
    }

    public static int warningTicks() {
        return SPEC.isLoaded() ? WARNING_TICKS.getAsInt() : DEFAULT_WARNING_TICKS;
    }

    public static int maxReach() {
        return SPEC.isLoaded() ? MAX_REACH.getAsInt() : DEFAULT_MAX_REACH;
    }

    public static int dirtStrength() {
        return SPEC.isLoaded() ? DIRT_STRENGTH.getAsInt() : DEFAULT_DIRT_STRENGTH;
    }

    public static int plankStrength() {
        return SPEC.isLoaded() ? PLANK_STRENGTH.getAsInt() : DEFAULT_PLANK_STRENGTH;
    }

    public static int metalStrength() {
        return SPEC.isLoaded() ? METAL_STRENGTH.getAsInt() : DEFAULT_METAL_STRENGTH;
    }

    public static int plankHang() {
        return SPEC.isLoaded() ? PLANK_HANG.getAsInt() : DEFAULT_PLANK_HANG;
    }

    public static int metalHang() {
        return SPEC.isLoaded() ? METAL_HANG.getAsInt() : DEFAULT_METAL_HANG;
    }

    public static int plankDrop() {
        return SPEC.isLoaded() ? PLANK_DROP.getAsInt() : DEFAULT_PLANK_DROP;
    }

    public static int metalDrop() {
        return SPEC.isLoaded() ? METAL_DROP.getAsInt() : DEFAULT_METAL_DROP;
    }

    public static boolean debrisDamage() {
        return SPEC.isLoaded() ? DEBRIS_DAMAGE.getAsBoolean() : DEFAULT_DEBRIS_DAMAGE;
    }
}
