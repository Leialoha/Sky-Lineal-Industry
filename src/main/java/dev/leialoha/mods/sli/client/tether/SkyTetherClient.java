package dev.leialoha.mods.sli.client.tether;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.tether.SkyTethers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyTetherClient {
    private static boolean wasGrounded = true;
    private static boolean wasAllowed;

    private SkyTetherClient() {
    }

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(SliBlocks.SKY_TETHER_MENU.get(), (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "sky_tether"));
        event.register(SliBlocks.CLOUD_CONDENSER_MENU.get(), (SkyMachineMenu menu, Inventory inventory, Component title) -> new SkyMachineScreen(menu, inventory, title, "cloud_condenser"));
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SliBlocks.SKY_TETHER_ENTITY.get(), context -> new SkyMachineRenderer<>(context, "sky_tether"));
        event.registerBlockEntityRenderer(SliBlocks.CLOUD_CONDENSER_ENTITY.get(), context -> new SkyMachineRenderer<>(context, "cloud_condenser"));
    }

    @SubscribeEvent
    static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SkyMachineRenderer.ROTOR, SkyMachineRenderer::createRotorLayer);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            wasGrounded = true;
            wasAllowed = false;
            return;
        }
        boolean allowed = SkyTethers.flying(player) && !player.getAbilities().mayfly;
        boolean grounded = player.onGround() || player.isInWater() || player.isPassenger() || player.isFallFlying();
        boolean tookOff = wasGrounded && !grounded;
        boolean entered = !wasAllowed && !grounded;
        if (allowed && (tookOff || entered) && !player.getAbilities().flying) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        wasGrounded = grounded;
        wasAllowed = allowed;
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        wasGrounded = true;
        wasAllowed = false;
    }
}
