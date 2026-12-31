package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.visit.Visits;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class CloudAccess {
    public static final int MARGIN = 8;
    public static final int BELOW = 16;
    public static final int ABOVE = 96;
    private static final int REACH = CloudLayout.MAX_REACH + MARGIN + 4;
    private static final double STAND_TOLERANCE = 1.0E-3;
    private static final double OVERLAP = 1.0E-5;
    private static final int SOFT_LANDING_TICKS = 20 * 30;
    private static final Map<Player, Near> SERVER_NEAR = new WeakHashMap<>();
    private static final Map<Player, Near> CLIENT_NEAR = new WeakHashMap<>();

    private CloudAccess() {
    }

    private static List<CloudPlatformEntity> cloudsAround(Level level, AABB box) {
        AABB area = new AABB(box.minX - REACH, box.minY - ABOVE - 1, box.minZ - REACH, box.maxX + REACH, box.maxY + BELOW + 1, box.maxZ + REACH);
        return level.getEntitiesOfClass(CloudPlatformEntity.class, area);
    }

    private static List<CloudPlatformEntity> cloudsNear(Player player) {
        Map<Player, Near> cache = player.level().isClientSide() ? CLIENT_NEAR : SERVER_NEAR;
        BlockPos at = player.blockPosition();
        Near near = cache.get(player);
        if (near == null || near.tick != player.tickCount || !near.at.equals(at)) {
            near = new Near(player.tickCount, at, cloudsAround(player.level(), player.getBoundingBox()));
            cache.put(player, near);
        }
        return near.clouds;
    }

    public static Access of(Player player, CloudPlatformEntity cloud) {
        return player.isSpectator() || player.canUseGameMasterBlocks() ? Access.BUILD : cloud.guard().accessOf(player.getUUID());
    }

    private static Access best(Player player, List<CloudPlatformEntity> clouds, BlockPos pos) {
        Access best = null;
        for (CloudPlatformEntity cloud : clouds) {
            if (!cloud.isRemoved() && cloud.owns(pos)) {
                Access access = of(player, cloud);
                best = best == null || access.allows(best) ? access : best;
            }
        }
        return best == null ? Access.BUILD : best;
    }

    public static Access at(Player player, BlockPos pos) {
        return best(player, cloudsAround(player.level(), new AABB(pos)), pos);
    }

    public static boolean isStranger(@Nullable Entity entity, CloudPlatformEntity cloud) {
        if (entity instanceof Player player) {
            return of(player, cloud) == Access.NONE;
        }
        return entity != null && entity.isVehicle() && entity.hasPassenger(rider -> rider instanceof Player player && of(player, cloud) == Access.NONE);
    }

    public static boolean isStrangerAround(Player player) {
        for (CloudPlatformEntity cloud : cloudsNear(player)) {
            if (!cloud.isRemoved() && of(player, cloud) == Access.NONE) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStrangerAt(Player player, BlockPos pos) {
        return best(player, cloudsNear(player), pos) == Access.NONE;
    }

    public static boolean fallsThrough(Player player, BlockPos pos, VoxelShape shape) {
        if (shape.isEmpty() || !isStrangerAround(player) || !isStrangerAt(player, pos)) {
            return false;
        }
        AABB block = shape.bounds().move(pos);
        AABB body = player.getBoundingBox();
        return block.maxY <= body.minY + STAND_TOLERANCE || block.intersects(body.deflate(OVERLAP));
    }

    public static Optional<UUID> ownerAt(Level level, BlockPos pos) {
        for (CloudPlatformEntity cloud : cloudsAround(level, new AABB(pos))) {
            if (!cloud.isRemoved() && cloud.owns(pos) && cloud.guard().owner().isPresent()) {
                return cloud.guard().owner();
            }
        }
        return Optional.empty();
    }

    public static Optional<CloudPlatformEntity> mainAt(Level level, BlockPos pos) {
        return cloudsAround(level, new AABB(pos)).stream()
                .filter(cloud -> !cloud.isRemoved() && !cloud.fading() && cloud.owns(pos) && cloud.guard().owner().isPresent())
                .findFirst().flatMap(CloudPlatformEntity::main);
    }

    public static Optional<CloudPlatformEntity> standingOn(Player player) {
        BlockPos at = player.blockPosition();
        return cloudsNear(player).stream()
                .filter(cloud -> !cloud.isRemoved() && !cloud.fading() && cloud.owns(at) && player.getY() >= cloud.surfaceY() - 1.0)
                .findFirst().flatMap(CloudPlatformEntity::main).filter(main -> main.owner().isPresent());
    }

    public static void set(MinecraftServer server, UUID owner, Guest guest) {
        Access before = CloudGuests.get(server).put(owner, guest);
        ServerPlayer player = server.getPlayerList().getPlayer(guest.id());
        for (ServerLevel level : server.getAllLevels()) {
            for (CloudPlatformEntity cloud : CloudPlatforms.all(level)) {
                if (cloud.guard().owner().filter(owner::equals).isEmpty()) {
                    continue;
                }
                cloud.refreshGuard();
                if (before != Access.NONE && guest.access() == Access.NONE && player != null && player.level() == level && !Visits.visiting(player, owner) && cloud.owns(player.blockPosition())) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING_TICKS, 0, false, false, true));
                }
            }
        }
    }

    private record Near(int tick, BlockPos at, List<CloudPlatformEntity> clouds) {
    }
}
