package dev.leialoha.mods.sli.platform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class CloudGround {
    private static final double PROBE = 0.02;
    private static final double SURFACE_TOLERANCE = 0.01;

    private CloudGround() {
    }

    public static boolean supports(Level level, BlockPos pos) {
        return !cloudsUnder(level, pos).isEmpty();
    }

    private static List<CloudPlatformEntity> cloudsUnder(Level level, BlockPos pos) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        AABB probe = new AABB(x - PROBE, pos.getY() - PROBE, z - PROBE, x + PROBE, pos.getY() + PROBE, z + PROBE);
        List<CloudPlatformEntity> clouds = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, probe)) {
            if (entity instanceof CloudCellPart part && part.isActive() && Math.abs(part.getBoundingBox().maxY - pos.getY()) <= SURFACE_TOLERANCE) {
                clouds.add(part.getParent());
            }
        }
        return clouds;
    }

    public static boolean carries(CloudPlatformEntity cloud, BlockPos pos) {
        return Math.abs(cloud.surfaceY() - pos.getY()) <= SURFACE_TOLERANCE && cloud.covers(cloud.cellAt(pos.getX(), pos.getZ()));
    }

    public static int density(Level level, BlockPos pos) {
        return density(cloudsUnder(level, pos), pos);
    }

    public static int density(Collection<CloudPlatformEntity> clouds, BlockPos pos) {
        int best = 0;
        for (CloudPlatformEntity cloud : clouds) {
            if (carries(cloud, pos)) {
                best = Math.max(best, cloud.densityAt(cloud.cellAt(pos.getX(), pos.getZ())));
            }
        }
        return best;
    }

    public static boolean nearCloud(Level level, BlockPos pos) {
        AABB area = new AABB(pos).inflate(CloudLayout.MAX_REACH);
        return !level.getEntitiesOfClass(CloudPlatformEntity.class, area).isEmpty();
    }
}
