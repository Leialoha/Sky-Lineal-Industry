package dev.leialoha.mods.sli.sky;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.CloudBoots;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudsDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, SkyLinealIndustry.id("clouds"));
    private static final int SLOW_FALLING_TICKS = 20 * 60;

    private CloudsDimension() {
    }

    public static boolean is(Level level) {
        return level.dimension().equals(LEVEL);
    }

    public static @Nullable ServerLevel get(MinecraftServer server) {
        return server.getLevel(LEVEL);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel clouds = get(event.getServer());
        if (clouds == null || clouds.players().isEmpty()) {
            return;
        }
        for (ServerPlayer player : List.copyOf(clouds.players())) {
            if (player.level() == clouds && player.isAlive() && player.getY() < clouds.getMinY()) {
                fallOut(player);
            }
        }
    }

    public static void fallOut(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        Entity falling = player.getRootVehicle();
        Vec3 motion = player.getKnownMovement();
        Vec3 at = new Vec3(falling.getX(), overworld.getMaxY() + 1.0, falling.getZ());
        falling.teleport(new TeleportTransition(overworld, at, motion, falling.getYRot(), falling.getXRot(), TeleportTransition.DO_NOTHING));
        CloudBoots.fellFromTheClouds(player);
        if (player.hasEffect(MobEffects.SLOW_FALLING)) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALLING_TICKS, 0, false, false, true));
        }
    }
}
