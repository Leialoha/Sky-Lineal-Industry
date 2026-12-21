package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.registry.SliEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class CloudPlatforms {
    private CloudPlatforms() {
    }

    public static List<CloudPlatformEntity> all(ServerLevel level) {
        List<CloudPlatformEntity> platforms = new ArrayList<>();
        level.getEntities(SliEntities.CLOUD_PLATFORM.get(), platform -> true, platforms);
        return platforms;
    }

    public static CloudPlatformEntity create(ServerPlayer player) {
        ServerLevel level = player.level();
        UUID owner = player.getUUID();
        for (CloudPlatformEntity existing : all(level)) {
            if (existing.owner().filter(owner::equals).isPresent()) {
                existing.discard();
            }
        }
        Vec3 feet = player.position();
        return spawn(level, owner, CloudLayout.generate(level.getSeed(), owner), feet.x, feet.y - CloudLayout.THICKNESS, feet.z);
    }

    public static CloudPlatformEntity spawn(ServerLevel level, UUID owner, CloudLayout layout, double x, double y, double z) {
        CloudPlatformEntity platform = new CloudPlatformEntity(SliEntities.CLOUD_PLATFORM.get(), level);
        platform.setPos(Math.round(x), Math.round(y + CloudLayout.THICKNESS) - CloudLayout.THICKNESS, Math.round(z));
        platform.configure(owner, layout);
        level.addFreshEntity(platform);
        return platform;
    }
}
