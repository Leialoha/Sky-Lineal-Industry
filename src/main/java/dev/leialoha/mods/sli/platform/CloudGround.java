package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.island.IslandCapture;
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
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        AABB probe = new AABB(x - PROBE, pos.getY() - PROBE, z - PROBE, x + PROBE, pos.getY() + PROBE, z + PROBE);
        return !level.getEntities((Entity) null, probe, entity -> entity instanceof CloudCellPart part
                && part.isActive()
                && Math.abs(part.getBoundingBox().maxY - pos.getY()) <= SURFACE_TOLERANCE).isEmpty();
    }

    public static int density(Level level, BlockPos pos) {
        int best = 0;
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, new AABB(pos).inflate(CloudLayout.MAX_REACH))) {
            CloudLayout.Cell cell = platform.cellAt(pos.getX(), pos.getZ());
            if (platform.covers(cell)) {
                best = Math.max(best, platform.densityAt(cell));
            }
        }
        return best;
    }

    public static boolean nearCloud(Level level, BlockPos pos) {
        AABB area = new AABB(pos).inflate(CloudLayout.MAX_REACH);
        return !level.getEntitiesOfClass(CloudPlatformEntity.class, area).isEmpty();
    }
}
