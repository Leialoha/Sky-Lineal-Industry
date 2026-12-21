package dev.leialoha.mods.sli.boots;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.bottle.CloudCreation;
import dev.leialoha.mods.sli.tether.SkyTethers;
import dev.leialoha.mods.sli.platform.CloudSupport;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudBoots {
    public static final int CHARGE_TICKS = 40;
    public static final int CHARGE_LATENCY = 5;
    public static final float SAVE_COST = 0.25F;
    public static final int JUMP_COST = 1;

    private static final Map<UUID, Boolean> FROM_A_CLOUD = new HashMap<>();
    private static final Map<UUID, Long> CHARGES = new HashMap<>();

    private CloudBoots() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(CloudBoots::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(BootsChargePayload.TYPE, BootsChargePayload.STREAM_CODEC, CloudBoots::handle);
    }

    private static void handle(BootsChargePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case START -> chargeStart(player);
                case RELEASE -> chargeRelease(player);
                case CANCEL -> CHARGES.remove(player.getUUID());
            }
        }
    }

    public static boolean canLaunchFrom(Player player) {
        return !SkyTethers.flying(player) && !CloudCreation.onACloud(player) && CloudCreation.openSkyAbove(player);
    }

    public static boolean wearing(Player player) {
        return player.getItemBySlot(EquipmentSlot.FEET).is(SliItems.CLOUD_BOOTS.get());
    }

    public static void fellFromTheClouds(ServerPlayer player) {
        FROM_A_CLOUD.put(player.getUUID(), true);
    }

    public static int saveCost(ItemStack boots) {
        return Mth.ceil(boots.getMaxDamage() * SAVE_COST);
    }

    public static void chargeStart(ServerPlayer player) {
        if (wearing(player) && canLaunchFrom(player)) {
            CHARGES.put(player.getUUID(), player.level().getGameTime());
        }
    }

    public static boolean chargeRelease(ServerPlayer player) {
        Long started = CHARGES.remove(player.getUUID());
        if (started == null || !wearing(player) || !canLaunchFrom(player) || player.level().getGameTime() - started < CHARGE_TICKS - CHARGE_LATENCY) {
            return false;
        }
        if (!CloudCreation.startWithoutBottle(player)) {
            return false;
        }
        player.getItemBySlot(EquipmentSlot.FEET).hurtAndBreak(JUMP_COST, player, EquipmentSlot.FEET);
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            boolean onCloud = CloudSupport.isSupported(player);
            if (onCloud || player.onGround() || player.isInWater() || player.isPassenger() || player.getAbilities().flying || player.isFallFlying()) {
                boolean fromACloud = onCloud || player.getAbilities().flying && SkyTethers.flying(player)
                        || player.onGround() && CloudCreation.onACloud(player);
                if (fromACloud || player.fallDistance <= player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)) {
                    FROM_A_CLOUD.put(player.getUUID(), fromACloud);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !wearing(player)) {
            return;
        }
        if (!FROM_A_CLOUD.getOrDefault(player.getUUID(), false)
                || event.getDistance() <= player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)
                || CloudCreation.onACloud(player)) {
            return;
        }
        event.setCanceled(true);
        CloudCreation.windBurst(player);
        player.resetFallDistance();
        FROM_A_CLOUD.put(player.getUUID(), false);
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        boots.hurtAndBreak(saveCost(boots), player, EquipmentSlot.FEET);
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FROM_A_CLOUD.remove(event.getEntity().getUUID());
        CHARGES.remove(event.getEntity().getUUID());
    }
}
