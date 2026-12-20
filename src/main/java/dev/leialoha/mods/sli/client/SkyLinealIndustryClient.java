package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.CloudPlatformRenderer;
import dev.leialoha.mods.sli.registry.SliEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@Mod(value = SkyLinealIndustry.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyLinealIndustryClient {
    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SliEntities.CLOUD_PLATFORM.get(), CloudPlatformRenderer::new);
    }
}
