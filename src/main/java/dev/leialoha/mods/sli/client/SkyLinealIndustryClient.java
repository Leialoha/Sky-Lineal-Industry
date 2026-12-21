package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.BottleRocketRenderer;
import dev.leialoha.mods.sli.client.render.CloudPlatformRenderer;
import dev.leialoha.mods.sli.client.render.SliRenderPipelines;
import dev.leialoha.mods.sli.registry.SliEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = SkyLinealIndustry.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyLinealIndustryClient {
    public SkyLinealIndustryClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SliClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SliEntities.CLOUD_PLATFORM.get(), CloudPlatformRenderer::new);
        event.registerEntityRenderer(SliEntities.BOTTLE_ROCKET.get(), BottleRocketRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        SliRenderPipelines.register(event);
    }
}
