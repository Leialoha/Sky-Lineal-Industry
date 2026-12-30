package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.BalloonEntity;
import dev.leialoha.mods.sli.balloon.Balloons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class BalloonClient {
    private static boolean attackHeld;

    private BalloonClient() {
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        attackHeld = Minecraft.getInstance().options.keyAttack.isDown();
    }

    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isAttack() || attackHeld || player == null || player.isSpectator() || player.getMainHandItem().has(DataComponents.PIERCING_WEAPON)) {
            return;
        }
        BalloonEntity balloon = aimedAt(player, minecraft.hitResult);
        if (balloon != null) {
            minecraft.gameMode.attack(player, balloon);
            player.connection.send(ServerboundPunchPacket.INSTANCE);
            event.setCanceled(true);
        }
    }

    public static @Nullable BalloonEntity aimedAt(LocalPlayer player, @Nullable HitResult hit) {
        if (Balloons.aimsAtHook(player)) {
            return null;
        }
        Vec3 eye = player.getEyePosition();
        double reach = player.entityInteractionRange();
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            reach = Math.min(reach, hit.getLocation().distanceTo(eye));
        }
        Vec3 ray = player.getLookAngle().scale(reach);
        AABB search = player.getBoundingBox().expandTowards(ray).inflate(1.0);
        EntityHitResult found = ProjectileUtil.getEntityHitResult(player, eye, eye.add(ray), search, BalloonClient::blocksAim, reach * reach);
        return found != null && found.getEntity() instanceof BalloonEntity balloon ? balloon : null;
    }

    private static boolean blocksAim(Entity entity) {
        return entity instanceof BalloonEntity ? entity.isAlive() : EntitySelector.CAN_BE_PICKED.test(entity);
    }
}
