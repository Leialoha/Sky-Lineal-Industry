package dev.leialoha.mods.sli.client.hook;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.BalloonItem;
import dev.leialoha.mods.sli.balloon.Balloons;
import dev.leialoha.mods.sli.hook.Clip;
import dev.leialoha.mods.sli.hook.Harness;
import dev.leialoha.mods.sli.hook.HookPayload;
import dev.leialoha.mods.sli.hook.HookPhysics;
import dev.leialoha.mods.sli.hook.SkyHookBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.hook.ZiplineRide;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
//? if >=26.4 {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
*///?} else {
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//?}

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class SkyHookClient {
    private static final float CLIMB = 0.15F;
    private static final int ROPE_SEND_TICKS = 4;
    private static final double CABLE_PICK = 0.6;
    private static final double CABLE_REACH = 5.0;
    private static final double MIN_ALONG = 0.1;

    private static final int DOUBLE_TAP_TICKS = 7;
    private static final double FALL_MARGIN = 0.5;
    private static final int CLIMB_SHOW_TICKS = 6;
    private static final Map<Integer, Climb> CLIMBS = new HashMap<>();
    private static boolean paying;
    private static double groundY;

    private static Clip ropeKey;
    private static float rope;
    private static boolean ropeSneak;
    private static int lastSneakTap = Integer.MIN_VALUE / 2;
    private static boolean ropeDirty;
    private static int ropeTicks;
    private static ZiplineRide line;
    private static BlockPos grabHook;
    private static Vec3 grabSide = Vec3.ZERO;
    private static boolean sneakHeld;
    private static boolean released;
    private static float grabProgress;
    private static Clip seenClip;

    private SkyHookClient() {
    }

    //? if >=26.4 {
    /*private static final DependentDeferredRegister.BlockEntityRenderers BLOCK_ENTITY_RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SkyLinealIndustry.MOD_ID);

    static {
        BLOCK_ENTITY_RENDERERS.registerRenderer(SliBlocks.SKY_HOOK_ENTITY, SkyHookRenderer::new);
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITY_RENDERERS.register(modBus);
    }
    *///?} else {
    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SliBlocks.SKY_HOOK_ENTITY.get(), SkyHookRenderer::new);
    }
    //?}

    @SubscribeEvent
    static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (!(avatar instanceof Player player)) {
                    return;
                }
                Clip clip = SkyHooks.clip(player);
                if (clip.grabbing()) {
                    state.rightArmPose = GrabPose.POSE.getValue();
                    state.leftArmPose = GrabPose.POSE.getValue();
                } else if (clip.clipped() && climbing(player)) {
                    state.rightArmPose = GrabPose.CLIMB.getValue();
                    state.leftArmPose = GrabPose.CLIMB.getValue();
                }
            }
        });
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            CLIMBS.clear();
            return;
        }
        long now = minecraft.level.getGameTime();
        CLIMBS.values().removeIf(climb -> now - climb.tick() > CLIMB_SHOW_TICKS * 4L);
        for (Player other : minecraft.level.players()) {
            if (other == minecraft.player) {
                continue;
            }
            Clip clip = SkyHooks.clip(other);
            if (!clip.clipped() || other.onGround()) {
                continue;
            }
            Climb last = CLIMBS.get(other.getId());
            if (last == null) {
                CLIMBS.put(other.getId(), new Climb(clip.rope(), now - CLIMB_SHOW_TICKS - 1));
            } else if (last.rope() != clip.rope()) {
                CLIMBS.put(other.getId(), new Climb(clip.rope(), now));
            }
        }
    }

    static boolean climbing(Player player) {
        Climb climb = CLIMBS.get(player.getId());
        return climb != null && player.level().getGameTime() - climb.tick() <= CLIMB_SHOW_TICKS;
    }

    private record Climb(float rope, long tick) {
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Clip clip = SkyHooks.clip(player);
        if (clip.clipped() && !clip.grabbing() && Balloons.flying(player)) {
            fly(player, clip);
            return;
        }
        if (!clip.clipped() || player.getAbilities().flying || player.isSpectator()) {
            reset();
            return;
        }
        if (!clip.grabbing() && !player.onGround()) {
            player.setDeltaMovement(HookPhysics.undrag(player.getDeltaMovement()));
        }
        if (clip.grabbing()) {
            ropeKey = null;
        } else if (!clip.key().equals(ropeKey)) {
            ropeKey = clip.key();
            rope = clip.rope();
            ropeDirty = false;
            ropeTicks = 0;
        }
        if (clip.hanging()) {
            line = null;
            grabHook = null;
            hang(player, clip);
        } else if (clip.grabbing()) {
            line = null;
            grab(player, clip);
        } else {
            grabHook = null;
            ride(player, clip);
        }
        seenClip = clip;
        player.resetFallDistance();
    }

    private static void hang(LocalPlayer player, Clip clip) {
        Vec3 anchor = SkyHooks.anchor(clip.hook());
        adjustRope(player, anchor, SkyHooks.maxRope(player, clip));
        HookPhysics.hang(player, anchor, rope, swingInput(player));
    }

    private static void adjustRope(LocalPlayer player, Vec3 anchor, float max) {
        Input keys = player.input.keyPresses;
        boolean sneak = keys.shift();
        boolean tapped = sneak && !ropeSneak;
        ropeSneak = sneak;
        float before = rope;
        Vec3 harness = SkyHooks.harnessPoint(player);
        boolean grounded = SkyHooks.grounded(player);
        if (grounded) {
            groundY = player.getY();
            paying = true;
        } else if (player.getY() < groundY - FALL_MARGIN) {
            paying = false;
        }
        if (grounded) {
            rope = (float) Math.clamp(harness.distanceTo(anchor), SkyHooks.MIN_ROPE, max);
        } else if (paying) {
            rope = (float) Math.clamp(Math.max(rope, harness.distanceTo(anchor)), SkyHooks.MIN_ROPE, max);
        } else {
            if (tapped) {
                if (player.tickCount - lastSneakTap <= DOUBLE_TAP_TICKS) {
                    rope = max;
                }
                lastSneakTap = player.tickCount;
            }
            if (keys.jump() && harness.y < anchor.y) {
                rope = Math.max(SkyHooks.MIN_ROPE, rope - CLIMB);
            } else if (sneak) {
                rope = Math.min(max, rope + CLIMB);
            }
        }
        rope = Math.min(rope, max);
        if (rope != before) {
            ropeDirty = true;
            if (!paying) {
                CLIMBS.put(player.getId(), new Climb(rope, player.level().getGameTime()));
            }
        }
        if (ropeDirty && (++ropeTicks >= ROPE_SEND_TICKS || rope == before)) {
            ClientPacketDistributor.sendToServer(HookPayload.rope(rope));
            ropeDirty = false;
            ropeTicks = 0;
        }
    }

    private static void grab(LocalPlayer player, Clip clip) {
        boolean sneak = player.input.keyPresses.shift();
        if (!clip.hook().equals(grabHook)) {
            grabHook = clip.hook();
            grabSide = HookPhysics.side(player.getYRot());
            sneakHeld = sneak;
            released = false;
            grabProgress = 0.0F;
        }
        if (!HookPhysics.sideLocked(grabProgress)) {
            grabSide = HookPhysics.side(player.getYRot());
        }
        if (sneak && !sneakHeld && !released) {
            ClientPacketDistributor.sendToServer(HookPayload.release());
            released = true;
        }
        sneakHeld = sneak;
        grabProgress = HookPhysics.grab(player, clip.hook(), grabProgress, player.getXRot(), grabSide);
        if (!released && SkyHooks.grounded(player)) {
            ClientPacketDistributor.sendToServer(HookPayload.release());
            released = true;
        }
    }

    private static Vec3 swingInput(LocalPlayer player) {
        float strafe = player.input.getMoveVector().x;
        float forward = player.input.getMoveVector().y;
        if (strafe == 0.0F && forward == 0.0F) {
            return Vec3.ZERO;
        }
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        Vec3 input = new Vec3(strafe * cos - forward * sin, 0.0, forward * cos + strafe * sin);
        return input.lengthSqr() > 1.0 ? input.normalize() : input;
    }

    private static void fly(LocalPlayer player, Clip clip) {
        ZiplineRide current = line;
        Clip seen = seenClip;
        reset();
        float reach = SkyHooks.maxRope(player, clip);
        if (clip.riding()) {
            line = current;
            seenClip = seen;
            pickLine(clip);
            changeLine(HookPhysics.fly(player, player.level(), line, reach));
            ropeKey = null;
        } else {
            HookPhysics.tether(player, SkyHooks.anchor(clip.hook()), reach);
        }
        seenClip = clip;
        player.resetFallDistance();
    }

    private static void pickLine(Clip clip) {
        if (line == null || !clip.equals(seenClip) && !clip.sameLine(line.from(), line.to())) {
            line = new ZiplineRide(clip.hook(), clip.other());
        }
    }

    private static void changeLine(ZiplineRide next) {
        if (!next.same(line.from(), line.to())) {
            ClientPacketDistributor.sendToServer(HookPayload.ride(next.from(), next.to()));
            ropeKey = Clip.riding(next.from(), next.to(), 0.0F);
        }
        line = next;
    }

    private static void ride(LocalPlayer player, Clip clip) {
        pickLine(clip);
        double push = 0.0;
        if (player.input.keyPresses.forward()) {
            Vec3 along = line.direction().multiply(1.0, 0.0, 1.0);
            Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
            if (along.length() > MIN_ALONG && look.lengthSqr() > 0.0) {
                push = Math.signum(along.dot(look));
            }
        }
        adjustRope(player, line.point(SkyHooks.harnessPoint(player)), SkyHooks.maxRope(player, clip));
        changeLine(HookPhysics.ride(player, player.level(), line, swingInput(player), push, rope));
    }

    @SubscribeEvent
    static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isUseItem() || player == null || !SkyHooks.wearingHarness(player) || holdsHookTool(player)) {
            return;
        }
        Clip clip = SkyHooks.clip(player);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double limit = CABLE_REACH;
        HitResult hit = minecraft.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, hit.getLocation().distanceTo(eye));
        }
        BlockPos bestFrom = null;
        BlockPos bestTo = null;
        double bestGap = CABLE_PICK;
        for (BlockPos pos : SkyHooks.REGISTRY.loaded(player.level())) {
            Optional<SkyHookBlockEntity> hook = SkyHooks.hook(player.level(), pos);
            if (hook.isEmpty()) {
                continue;
            }
            for (BlockPos other : hook.get().links()) {
                if (other.compareTo(pos) <= 0 || clip.sameLine(pos, other) || !SkyHooks.linked(player.level(), pos, other)) {
                    continue;
                }
                double[] gap = rayToSegment(eye, look, limit, SkyHooks.anchor(pos), SkyHooks.anchor(other));
                if (gap[0] < bestGap) {
                    bestGap = gap[0];
                    bestFrom = pos;
                    bestTo = other;
                }
            }
        }
        if (bestFrom != null) {
            ClientPacketDistributor.sendToServer(HookPayload.ride(bestFrom, bestTo));
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static boolean holdsHookTool(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(SliItems.TETHERING_CABLE.get()) || held.is(SliItems.ROPE.get()) || held.getItem() instanceof BalloonItem) {
                return true;
            }
        }
        return false;
    }

    static double[] rayToSegment(Vec3 origin, Vec3 dir, double reach, Vec3 a, Vec3 b) {
        Vec3 ray = dir.scale(reach);
        Vec3 seg = b.subtract(a);
        Vec3 offset = origin.subtract(a);
        double rr = ray.dot(ray);
        double ss = seg.dot(seg);
        double rs = ray.dot(seg);
        double ro = ray.dot(offset);
        double so = seg.dot(offset);
        double denominator = rr * ss - rs * rs;
        double s = denominator > 1.0E-9 ? Math.clamp((rs * so - ss * ro) / denominator, 0.0, 1.0) : 0.0;
        double u = ss > 1.0E-9 ? Math.clamp((rs * s + so) / ss, 0.0, 1.0) : 0.0;
        s = rr > 1.0E-9 ? Math.clamp((rs * u - ro) / rr, 0.0, 1.0) : 0.0;
        Vec3 onRay = origin.add(ray.scale(s));
        Vec3 onSegment = a.add(seg.scale(u));
        return new double[]{onRay.distanceTo(onSegment), s * reach};
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static void reset() {
        paying = false;
        ropeKey = null;
        ropeDirty = false;
        ropeTicks = 0;
        line = null;
        grabHook = null;
        seenClip = null;
    }
}
