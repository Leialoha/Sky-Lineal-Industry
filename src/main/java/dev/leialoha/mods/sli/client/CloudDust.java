package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class CloudDust {
    private static final double MAX_DISTANCE_SQR = 64.0 * 64.0;
    private static final double MIN_SPEED_SQR = 0.03 * 0.03;
    private static final float WALK_CHANCE = 0.3F;
    private static final int SPRINT_COUNT = 2;

    private CloudDust() {
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused() || !SliClientConfig.CLOUD_DUST.getAsBoolean()) {
            return;
        }
        for (AbstractClientPlayer player : level.players()) {
            if (minecraft.player != null && player.distanceToSqr(minecraft.player) > MAX_DISTANCE_SQR) {
                continue;
            }
            double dx = player.getX() - player.xo;
            double dz = player.getZ() - player.zo;
            if (dx * dx + dz * dz < MIN_SPEED_SQR || player.isSpectator() || !CloudSupport.isSupported(player)) {
                continue;
            }
            kickUp(level, player, dx, dz);
        }
    }

    private static void kickUp(ClientLevel level, AbstractClientPlayer player, double dx, double dz) {
        RandomSource random = player.getRandom();
        int count = player.isSprinting() ? SPRINT_COUNT : (random.nextFloat() < WALK_CHANCE ? 1 : 0);
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (random.nextDouble() - 0.5) * player.getBbWidth();
            double z = player.getZ() + (random.nextDouble() - 0.5) * player.getBbWidth();
            double back = 0.15 + random.nextDouble() * 0.2;
            double vx = -dx * back + Mth.nextDouble(random, -0.02, 0.02);
            double vz = -dz * back + Mth.nextDouble(random, -0.02, 0.02);
            double vy = Mth.nextDouble(random, 0.01, player.isSprinting() ? 0.06 : 0.03);
            level.addParticle(ParticleTypes.CLOUD, x, player.getY() + 0.05, z, vx, vy, vz);
        }
    }
}
