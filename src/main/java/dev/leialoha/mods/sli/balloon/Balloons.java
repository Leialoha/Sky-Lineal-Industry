package dev.leialoha.mods.sli.balloon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.flight.SkyFlight;
import dev.leialoha.mods.sli.hook.Clip;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class Balloons {
    public static final int MAX = 5;
    public static final int KEPT = 2;
    public static final int POP_TICKS = 20;
    public static final Identifier LIFT = SkyLinealIndustry.id("balloons");
    public static final MapCodec<List<DyeColor>> CODEC = Codec.list(DyeColor.CODEC, 0, MAX).fieldOf("colors");
    private static final double[] LIFTED = {0.0, 0.0, 0.15, 0.35, 0.6, 0.6};
    private static final double HOOK_REACH = 5.0;
    private static final Map<UUID, Tied> TIED = new HashMap<>();

    private Balloons() {
    }

    public static List<DyeColor> held(Player player) {
        return player.getData(SliData.BALLOONS);
    }

    public static int count(Player player) {
        return held(player).size();
    }

    public static double lifted(int count) {
        return LIFTED[Math.clamp(count, 0, MAX)];
    }

    public static Item item(DyeColor color) {
        return SliItems.BALLOONS.get(color).get();
    }

    public static List<BalloonEntity> entities(Player player) {
        Tied tied = TIED.get(player.getUUID());
        return tied == null ? List.of() : List.copyOf(tied.balloons);
    }

    public static boolean flying(Player player) {
        return player.getAbilities().flying && SkyFlight.has(player, LIFT);
    }

    public static boolean tie(ServerPlayer player, DyeColor color) {
        List<DyeColor> held = held(player);
        if (held.size() >= MAX) {
            SkyHooks.tell(player, "sli.balloon.full", MAX);
            return false;
        }
        List<DyeColor> more = new ArrayList<>(held);
        more.add(color);
        player.setData(SliData.BALLOONS, List.copyOf(more));
        sound(player.level(), player.getEyePosition(), SoundEvents.LEAD_TIED, 1.0F);
        update(player);
        return true;
    }

    public static boolean untie(ServerPlayer player, BalloonEntity balloon) {
        DyeColor color = balloon.color();
        if (!remove(player, balloon)) {
            return false;
        }
        ItemStack back = new ItemStack(item(color));
        if (!player.getInventory().add(back)) {
            player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), back));
        }
        sound(player.level(), player.getEyePosition(), SoundEvents.LEAD_UNTIED, 1.0F);
        return true;
    }

    public static boolean pop(ServerPlayer player, BalloonEntity balloon) {
        ServerLevel level = player.level();
        Vec3 at = balloon.getBoundingBox().getCenter();
        int rgb = BalloonColors.rgb(balloon.color());
        if (!remove(player, balloon)) {
            return false;
        }
        level.sendParticles(new DustParticleOptions(rgb, 1.0F), at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.0);
        sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.8F);
        return true;
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 0.7F, pitch);
    }

    private static boolean remove(ServerPlayer player, BalloonEntity balloon) {
        Tied tied = TIED.get(player.getUUID());
        int slot = tied == null ? -1 : tied.balloons.indexOf(balloon);
        List<DyeColor> held = held(player);
        if (slot < 0 || slot >= held.size()) {
            return false;
        }
        tied.balloons.remove(slot);
        balloon.discard();
        List<DyeColor> fewer = new ArrayList<>(held);
        fewer.remove(slot);
        player.setData(SliData.BALLOONS, List.copyOf(fewer));
        update(player);
        return true;
    }

    private static void update(ServerPlayer player) {
        lift(player);
        arrange(player);
    }

    private static void lift(ServerPlayer player) {
        int count = count(player);
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            double amount = -lifted(count);
            AttributeModifier current = gravity.getModifier(LIFT);
            if (amount == 0.0) {
                gravity.removeModifier(LIFT);
            } else if (current == null || current.amount() != amount) {
                gravity.addOrUpdateTransientModifier(new AttributeModifier(LIFT, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        if (count == MAX && SkyHooks.clipped(player)) {
            SkyFlight.grant(player, LIFT);
        } else {
            SkyFlight.revoke(player, LIFT);
        }
        if (count > KEPT) {
            player.resetFallDistance();
        }
    }

    private static void arrange(ServerPlayer player) {
        List<DyeColor> held = held(player);
        boolean shown = !held.isEmpty() && player.isAlive() && !player.isRemoved() && !player.isSpectator();
        Tied tied = TIED.get(player.getUUID());
        if (!shown) {
            if (tied != null) {
                tied.clear();
            }
            return;
        }
        if (tied == null) {
            tied = new Tied();
            TIED.put(player.getUUID(), tied);
        }
        List<BalloonEntity> balloons = tied.balloons;
        while (balloons.size() > held.size()) {
            balloons.removeLast().discard();
        }
        for (int slot = 0; slot < held.size(); slot++) {
            BalloonEntity balloon = slot < balloons.size() ? balloons.get(slot) : null;
            if (balloon == null || balloon.isRemoved() || balloon.level() != player.level() || balloon.owner() != player) {
                if (balloon != null) {
                    balloon.discard();
                    balloons.set(slot, BalloonEntity.spawn(player, held.get(slot)));
                } else {
                    balloons.add(BalloonEntity.spawn(player, held.get(slot)));
                }
            }
            balloons.get(slot).arrange(slot, held.size());
        }
    }

    private static void tick(ServerPlayer player) {
        Clip clip = SkyHooks.clip(player);
        update(player);
        Tied tied = TIED.get(player.getUUID());
        if (tied == null) {
            return;
        }
        if (clip.clipped() || tied.balloons.size() <= KEPT) {
            tied.popTicks = 0;
        } else if (++tied.popTicks >= POP_TICKS) {
            tied.popTicks = 0;
            pop(player, tied.balloons.getLast());
        }
        if (clip.clipped() && flying(player)) {
            if (clip.grabbing()) {
                SkyHooks.release(player);
            }
            SkyHooks.setRope(player, SkyHooks.maxRope(player, SkyHooks.clip(player)));
        }
    }

    static boolean reachesForBalloon(Player player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && !aimsAtHook(player);
    }

    public static boolean aimsAtHook(Player player) {
        Clip clip = SkyHooks.clip(player);
        return clip.onHook() && aimsAt(player, clip.hook())
                || clip.riding() && (aimsAt(player, clip.hook()) || aimsAt(player, clip.other()));
    }

    private static boolean aimsAt(Player player, BlockPos hook) {
        Vec3 eye = player.getEyePosition();
        return new AABB(hook).clip(eye, eye.add(player.getLookAngle().scale(HOOK_REACH))).isPresent();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tick(player);
        }
    }

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof BalloonEntity balloon) {
            event.setCanceled(true);
            if (balloon.owner() instanceof ServerPlayer owner) {
                pop(owner, balloon);
            }
        }
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && count(player) > KEPT) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        for (DyeColor color : held(player)) {
            ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getEyeY(), player.getZ(), new ItemStack(item(color)));
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
        player.setData(SliData.BALLOONS, List.of());
        update(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Tied tied = TIED.remove(event.getEntity().getUUID());
        if (tied != null) {
            tied.clear();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TIED.clear();
    }

    private static final class Tied {
        private final List<BalloonEntity> balloons = new ArrayList<>();
        private int popTicks;

        private void clear() {
            this.balloons.forEach(BalloonEntity::discard);
            this.balloons.clear();
            this.popTicks = 0;
        }
    }
}
