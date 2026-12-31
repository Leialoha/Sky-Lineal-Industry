package dev.leialoha.mods.sli.client.machine;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.registry.SliBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//? if >=26.4 {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
*///?} else {
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
//?}

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyMachineClient {
    private SkyMachineClient() {
    }

    //? if >=26.4 {
    /*private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SkyLinealIndustry.MOD_ID);
    private static final DependentDeferredRegister.BlockEntityRenderers BLOCK_ENTITY_RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SkyLinealIndustry.MOD_ID);

    static {
        SCREENS.registerScreen(SliBlocks.CLOUD_CONDENSER_MENU, (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "cloud_condenser"));
        SCREENS.registerScreen(SliBlocks.BREEZE_TRANSFORMER_MENU, (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "breeze_transformer"));
        SCREENS.registerScreen(SliBlocks.CHANNELED_WINDS_MENU, ChanneledWindsScreen::new);
        BLOCK_ENTITY_RENDERERS.registerRenderer(SliBlocks.BREEZE_TRANSFORMER_ENTITY, BreezeTransformerRenderer::new);
        BLOCK_ENTITY_RENDERERS.registerRenderer(SliBlocks.CLOUD_CONDENSER_ENTITY, context -> new SkyMachineRenderer<>(context, "cloud_condenser"));
    }

    public static void register(IEventBus modBus) {
        SCREENS.register(modBus);
        BLOCK_ENTITY_RENDERERS.register(modBus);
    }
    *///?} else {
    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(SliBlocks.CLOUD_CONDENSER_MENU.get(), (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "cloud_condenser"));
        event.register(SliBlocks.BREEZE_TRANSFORMER_MENU.get(), (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "breeze_transformer"));
        event.register(SliBlocks.CHANNELED_WINDS_MENU.get(), ChanneledWindsScreen::new);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SliBlocks.BREEZE_TRANSFORMER_ENTITY.get(), BreezeTransformerRenderer::new);
        event.registerBlockEntityRenderer(SliBlocks.CLOUD_CONDENSER_ENTITY.get(), context -> new SkyMachineRenderer<>(context, "cloud_condenser"));
    }
    //?}

    @SubscribeEvent
    static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SkyMachineRenderer.ROTOR, SkyMachineRenderer::createRotorLayer);
    }
}
