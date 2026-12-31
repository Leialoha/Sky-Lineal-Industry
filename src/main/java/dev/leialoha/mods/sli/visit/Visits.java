package dev.leialoha.mods.sli.visit;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.bottle.ReturnPoint;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.sky.CloudMoves;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class Visits {
    public static final int WRAP_TICKS = 10;
    private static final int MISSING_TICKS = 40;
    private static final double TELEPORTED = 32.0;
    private static final int CLEAR_SEARCH = 16;
    private static final int GROUND_SEARCH = 8;
    private static final int SOFT_LANDING_TICKS = 20 * 60;
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private Visits() {
    }

    private static final class Watch {
        Vec3 last;
        int missing;
        int wrapped;

        Watch(Vec3 last) {
            this.last = last;
        }
    }

    public static Optional<Visit> of(Player player) {
        return player.getData(SliData.VISIT);
    }

    public static boolean visiting(Player player, UUID host) {
        return of(player).filter(visit -> visit.host().equals(host)).isPresent();
    }

    public static void begin(ServerPlayer player, UUID host) {
        ReturnPoint from = of(player).map(Visit::from).orElseGet(() -> ReturnPoint.here(player));
        player.setData(SliData.VISIT, Optional.of(new Visit(host, from)));
        WATCHES.remove(player.getUUID());
    }

    public static void end(ServerPlayer player) {
        if (of(player).isPresent()) {
            player.setData(SliData.VISIT, Optional.empty());
        }
        WATCHES.remove(player.getUUID());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            of(player).ifPresent(visit -> tick(player, visit));
        }
    }

    private static void tick(ServerPlayer player, Visit visit) {
        if (!player.isAlive() || player.isSpectator() || CloudCreation.phase(player.getUUID()).isPresent()) {
            WATCHES.remove(player.getUUID());
            return;
        }
        Watch watch = WATCHES.computeIfAbsent(player.getUUID(), key -> new Watch(player.position()));
        boolean teleported = watch.last.distanceTo(player.position()) > TELEPORTED;
        watch.last = player.position();
        if (watch.wrapped > 0) {
            wrap(player, visit, watch);
        } else if (teleported) {
            end(player);
        } else if (hasLeft(player, visit.host(), watch)) {
            goHome(player);
        }
    }

    private static boolean hasLeft(ServerPlayer player, UUID host, Watch watch) {
        ServerLevel level = player.level();
        List<CloudPlatformEntity> clouds = CloudPlatforms.all(level).stream()
                .filter(cloud -> !cloud.isRemoved() && !cloud.fading() && cloud.guard().owner().filter(host::equals).isPresent())
                .toList();
        if (clouds.isEmpty()) {
            boolean certain = player.connection.hasClientLoaded() && level.areEntitiesLoaded(ChunkPos.pack(player.blockPosition()));
            watch.missing = certain ? watch.missing + 1 : 0;
            return watch.missing > MISSING_TICKS;
        }
        watch.missing = 0;
        if (CloudAccess.of(player, clouds.getFirst()) == Access.NONE) {
            return true;
        }
        double lowest = clouds.stream().mapToDouble(CloudPlatformEntity::surfaceY).min().orElseThrow();
        return player.getY() < lowest - CloudAccess.BELOW && !SkyHooks.clipped(player) && !player.getAbilities().flying;
    }

    public static void goHome(ServerPlayer player) {
        if (of(player).isEmpty()) {
            return;
        }
        Watch watch = WATCHES.computeIfAbsent(player.getUUID(), key -> new Watch(player.position()));
        if (watch.wrapped > 0) {
            return;
        }
        watch.last = player.position();
        watch.wrapped = 1;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_INHALE, SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    private static void wrap(ServerPlayer player, Visit visit, Watch watch) {
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), Vec3.ZERO));
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(), 24, 0.45, 0.6, 0.45, 0.01);
        if (++watch.wrapped > WRAP_TICKS) {
            end(player);
            bringHome(player, visit.from());
        }
    }

    private static void bringHome(ServerPlayer player, ReturnPoint from) {
        ServerLevel level = player.level().getServer().getLevel(from.dimension());
        player.closeContainer();
        player.stopRiding();
        SkyHooks.unclip(player);
        if (level == null) {
            softLanding(player);
            return;
        }
        level.getChunkAt(BlockPos.containing(from.position()));
        Vec3 at = clearSpot(level, player, from.position());
        AABB body = player.getDimensions(player.getPose()).makeBoundingBox(at).deflate(1.0E-3);
        boolean ground = !level.noCollision(player, body.expandTowards(0.0, -GROUND_SEARCH, 0.0));
        puff(player);
        if (player.teleport(new TeleportTransition(level, at, Vec3.ZERO, from.yRot(), from.xRot(), TeleportTransition.DO_NOTHING)) == null) {
            softLanding(player);
            return;
        }
        player.resetFallDistance();
        puff(player);
        if (!ground) {
            softLanding(player);
            CloudMoves.settle(player, at);
        }
    }

    private static Vec3 clearSpot(ServerLevel level, ServerPlayer player, Vec3 from) {
        for (int up = 0; up <= CLEAR_SEARCH; up++) {
            Vec3 at = from.add(0.0, up, 0.0);
            if (level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(at).deflate(1.0E-3))) {
                return at;
            }
        }
        return from;
    }

    private static void softLanding(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING_TICKS, 0, false, false, true));
        CloudBoots.fellFromTheClouds(player);
    }

    private static void puff(ServerPlayer player) {
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(), 60, 0.5, 0.8, 0.5, 0.08);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_LAND, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WATCHES.clear();
    }
}
