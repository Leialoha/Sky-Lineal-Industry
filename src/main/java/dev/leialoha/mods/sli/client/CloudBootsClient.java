package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.BootsChargePayload;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.web.Web;
//? if <26.4 {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
//? if >=26.4 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
*///?} else {
import net.minecraft.client.renderer.RenderPipelines;
//?}
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
//? if >=26.4 {
/*import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
*///?} else {
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
//?}
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class CloudBootsClient {
    private static final Identifier BAR_BACKGROUND = Identifier.withDefaultNamespace("hud/jump_bar_background");
    private static final Identifier BAR_PROGRESS = Identifier.withDefaultNamespace("hud/jump_bar_progress");
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;

    private static boolean charging;
    private static int chargeTicks;
    private static boolean jumpWasDown;
    private static boolean armed;

    private CloudBootsClient() {
    }

    @SubscribeEvent
    //? if >=26.4 {
    /*static void onRegisterLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CONTEXTUAL_INFO_BAR, SkyLinealIndustry.id("boots_charge"), CloudBootsClient::renderBar);
    }
    *///?} else {
    static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CONTEXTUAL_INFO_BAR, SkyLinealIndustry.id("boots_charge"), CloudBootsClient::renderBar);
    }
    //?}

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Input keys = event.getInput().keyPresses;
        boolean jumpDown = keys.jump();
        boolean pressed = jumpDown && !jumpWasDown;
        jumpWasDown = jumpDown;
        boolean able = CloudBoots.wearing(player) && !player.isInWater() && !player.isPassenger() && !player.getAbilities().flying
                && CloudBoots.canLaunchFrom(player);
        if (!able || !jumpDown) {
            armed = false;
            if (charging) {
                stop(able ? BootsChargePayload.Action.RELEASE : BootsChargePayload.Action.CANCEL);
            }
            return;
        }
        if (charging) {
            chargeTicks = Math.min(chargeTicks + 1, CloudBoots.CHARGE_TICKS);
            if (chargeTicks == CloudBoots.CHARGE_TICKS - 1) {
                player.playSound(SoundEvents.BREEZE_CHARGE, 0.6F, 1.2F);
            }
            puff(player);
            event.getInput().keyPresses = withJump(keys, false);
            return;
        }
        if (pressed && player.onGround() && (!CloudCreation.onACloud(player) || Web.aimed(player).isPresent())) {
            armed = true;
            return;
        }
        if (armed && !player.onGround()) {
            armed = false;
            charging = true;
            chargeTicks = 0;
            ClientPacketDistributor.sendToServer(new BootsChargePayload(BootsChargePayload.Action.START));
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        charging = false;
        chargeTicks = 0;
        jumpWasDown = false;
        armed = false;
    }

    private static void stop(BootsChargePayload.Action action) {
        charging = false;
        chargeTicks = 0;
        ClientPacketDistributor.sendToServer(new BootsChargePayload(action));
    }

    private static Input withJump(Input keys, boolean jump) {
        return new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), jump, keys.shift(), keys.sprint());
    }

    private static void puff(LocalPlayer player) {
        if (chargeTicks % 2 != 0) {
            return;
        }
        float spread = 0.2F + 0.4F * chargeTicks / CloudBoots.CHARGE_TICKS;
        double x = player.getX() + (player.getRandom().nextFloat() - 0.5F) * 2.0F * spread;
        double z = player.getZ() + (player.getRandom().nextFloat() - 0.5F) * 2.0F * spread;
        player.level().addParticle(ParticleTypes.CLOUD, x, player.getY() + 0.05, z, 0.0, 0.02, 0.0);
    }

    //? if >=26.4 {
    /*private static void renderBar(GuiGraphicsExtractor graphics) {
        if (!charging) {
            return;
        }
        float partial = chargeTicks >= CloudBoots.CHARGE_TICKS ? 0.0F : Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int progress = barProgress(partial);
        int left = (graphics.guiWidth() - BAR_WIDTH) / 2;
        int top = graphics.guiHeight() - 24 - BAR_HEIGHT;
        graphics.blitSprite(GuiPipeline.TEXTURED, BAR_BACKGROUND, left, top, BAR_WIDTH, BAR_HEIGHT);
        if (progress > 0) {
            graphics.blitSprite(GuiPipeline.TEXTURED, BAR_PROGRESS, BAR_WIDTH, BAR_HEIGHT, 0, 0, left, top, progress, BAR_HEIGHT);
        }
    }
    *///?} else {
    private static void renderBar(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!charging) {
            return;
        }
        float partial = chargeTicks >= CloudBoots.CHARGE_TICKS ? 0.0F : deltaTracker.getGameTimeDeltaPartialTick(false);
        int progress = barProgress(partial);
        int left = (graphics.guiWidth() - BAR_WIDTH) / 2;
        int top = graphics.guiHeight() - 24 - BAR_HEIGHT;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_BACKGROUND, left, top, BAR_WIDTH, BAR_HEIGHT);
        if (progress > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BAR_PROGRESS, BAR_WIDTH, BAR_HEIGHT, 0, 0, left, top, progress, BAR_HEIGHT);
        }
    }
    //?}

    private static int barProgress(float partial) {
        return Mth.floor(Math.clamp((chargeTicks + partial) / CloudBoots.CHARGE_TICKS, 0.0F, 1.0F) * (BAR_WIDTH + 1));
    }
}
