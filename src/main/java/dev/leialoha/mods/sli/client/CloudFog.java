package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.CloudPlatformRenderer;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector4fc;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class CloudFog {
    private static final double SEARCH_RADIUS = 24.0;
    private static final float EASE = 0.2F;
    private static final float FAR_INSIDE = 14.0F;
    private static final float NEAR_INSIDE = 0.0F;
    private static final float COLOR_BLEND = 0.7F;

    private static float previous;
    private static float current;

    private CloudFog() {
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        previous = current;
        float target = minecraft.level != null ? insideAmount(minecraft.level, minecraft.gameRenderer.mainCamera().position()) : 0.0F;
        current += (target - current) * EASE;
    }

    @SubscribeEvent
    static void onRenderFog(ViewportEvent.RenderFog event) {
        float amount = amount((float) event.getPartialTick());
        if (amount <= 0.0F || (event.getType() != FogType.NONE && event.getType() != FogType.ATMOSPHERIC)) {
            return;
        }
        event.setFarPlaneDistance(Mth.lerp(amount, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), FAR_INSIDE)));
        event.setNearPlaneDistance(Mth.lerp(amount, event.getNearPlaneDistance(), Math.min(event.getNearPlaneDistance(), NEAR_INSIDE)));
    }

    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float partialTick = (float) event.getPartialTick();
        float amount = amount(partialTick) * COLOR_BLEND;
        if (amount <= 0.0F) {
            return;
        }
        Camera camera = event.getCamera();
        Vector4fc cloud = camera.attributeProbe().getValue(EnvironmentAttributes.CLOUD_COLOR, partialTick);
        event.setRed(Mth.lerp(amount, event.getRed(), cloud.x()));
        event.setGreen(Mth.lerp(amount, event.getGreen(), cloud.y()));
        event.setBlue(Mth.lerp(amount, event.getBlue(), cloud.z()));
    }

    private static float amount(float partialTick) {
        float value = Mth.lerp(partialTick, previous, current);
        return value < 0.001F ? 0.0F : value;
    }

    private static float insideAmount(ClientLevel level, Vec3 eye) {
        AABB search = AABB.ofSize(eye, SEARCH_RADIUS * 2.0, SEARCH_RADIUS * 2.0, SEARCH_RADIUS * 2.0);
        float amount = 0.0F;
        for (CloudPlatformEntity platform : level.getEntitiesOfClass(CloudPlatformEntity.class, search)) {
            amount = Math.max(amount, CloudPlatformRenderer.insideAmount(platform, eye));
        }
        return amount;
    }
}
