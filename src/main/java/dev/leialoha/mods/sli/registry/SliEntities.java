package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.CloudGuard;
import dev.leialoha.mods.sli.balloon.BalloonEntity;
import dev.leialoha.mods.sli.bottle.BottleRocketEntity;
import dev.leialoha.mods.sli.platform.CloudClaims;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SliEntities {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(SkyLinealIndustry.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CloudPlatformEntity>> CLOUD_PLATFORM = ENTITIES.registerEntityType(
            "cloud_platform",
            CloudPlatformEntity::new,
            MobCategory.MISC,
            builder -> builder.sized(0.5F, 0.25F).noLootTable().noSummon().fireImmune().clientTrackingRange(10).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<BottleRocketEntity>> BOTTLE_ROCKET = ENTITIES.registerEntityType(
            "bottle_rocket",
            BottleRocketEntity::new,
            MobCategory.MISC,
            builder -> builder.sized(0.25F, 0.25F).noLootTable().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<BalloonEntity>> BALLOON = ENTITIES.registerEntityType(
            "balloon",
            BalloonEntity::new,
            MobCategory.MISC,
            builder -> builder.sized(0.5F, 0.7F).noLootTable().noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(Integer.MAX_VALUE));

    private static final DeferredRegister<EntityDataSerializer<?>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, SkyLinealIndustry.MOD_ID);

    static {
        SERIALIZERS.register("cloud_claims", () -> CloudClaims.SERIALIZER);
        SERIALIZERS.register("cloud_guard", () -> CloudGuard.SERIALIZER);
    }

    private SliEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SERIALIZERS.register(modBus);
    }
}
