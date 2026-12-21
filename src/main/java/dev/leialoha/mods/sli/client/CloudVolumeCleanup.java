package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.CloudPlatformRenderer;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
final class CloudVolumeCleanup {
    private CloudVolumeCleanup() {
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        CloudPlatformRenderer.releaseStale(Minecraft.getInstance().level);
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CloudPlatformRenderer.releaseStale(null);
    }
}
