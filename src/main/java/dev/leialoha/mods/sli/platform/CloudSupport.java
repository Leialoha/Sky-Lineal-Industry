package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.CloudAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudSupport {
    private static final double TOLERANCE = 0.05;

    private CloudSupport() {
    }

    public static boolean isSupported(Entity entity) {
        AABB box = entity.getBoundingBox();
        AABB feet = new AABB(box.minX, box.minY - TOLERANCE, box.minZ, box.maxX, box.minY + TOLERANCE, box.maxZ);
        return !entity.level().getEntities(entity, feet, other -> other instanceof CloudCellPart part
                && part.isActive()
                && !CloudAccess.isStranger(entity, part.getParent())
                && Math.abs(part.getBoundingBox().maxY - box.minY) <= TOLERANCE).isEmpty();
    }

    public static void markSupported(ServerPlayer player) {
        if (!player.verticalCollisionBelow && isSupported(player)) {
            player.verticalCollisionBelow = true;
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            markSupported(player);
        }
    }
}
