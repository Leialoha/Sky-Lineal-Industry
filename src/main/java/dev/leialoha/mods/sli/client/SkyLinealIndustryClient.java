package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.render.BalloonRenderer;
import dev.leialoha.mods.sli.client.render.BottleRocketRenderer;
import dev.leialoha.mods.sli.client.render.CloudPlatformRenderer;
import dev.leialoha.mods.sli.client.render.SliRenderPipelines;
import dev.leialoha.mods.sli.registry.SliEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
//? if >=26.4 {
/*import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.client.hook.SkyHookClient;
import dev.leialoha.mods.sli.client.machine.SkyMachineClient;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
*///?} else {
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//?}
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = SkyLinealIndustry.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyLinealIndustryClient {
    //? if >=26.4 {
    /*private static final DependentDeferredRegister.EntityRenderers ENTITY_RENDERERS = DependentDeferredRegister.createEntityRenderers(SkyLinealIndustry.MOD_ID);

    static {
        ENTITY_RENDERERS.registerRenderer(SliEntities.CLOUD_PLATFORM, CloudPlatformRenderer::new);
        ENTITY_RENDERERS.registerRenderer(SliEntities.BOTTLE_ROCKET, BottleRocketRenderer::new);
        ENTITY_RENDERERS.registerRenderer(SliEntities.BALLOON, BalloonRenderer::new);
    }
    *///?}

    public SkyLinealIndustryClient(ModContainer container, IEventBus modBus) {
        container.registerConfig(ModConfig.Type.CLIENT, SliClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        //? if >=26.4 {
        /*ENTITY_RENDERERS.register(modBus);
        SkyMachineClient.register(modBus);
        SkyHookClient.register(modBus);
        *///?}
    }

    //? if <26.4 {
    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SliEntities.CLOUD_PLATFORM.get(), CloudPlatformRenderer::new);
        event.registerEntityRenderer(SliEntities.BOTTLE_ROCKET.get(), BottleRocketRenderer::new);
        event.registerEntityRenderer(SliEntities.BALLOON.get(), BalloonRenderer::new);
    }
    //?}

    @SubscribeEvent
    static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        SliRenderPipelines.register(event);
    }
}
