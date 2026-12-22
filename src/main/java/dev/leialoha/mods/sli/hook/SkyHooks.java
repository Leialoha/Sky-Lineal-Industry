package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.compat.CuriosSlots;
import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.platform.CloudSupport;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class SkyHooks {
    public static final MachineRegistry REGISTRY = new MachineRegistry((level, pos) -> {
    });
    public static final double HARNESS_HEIGHT = 0.9;
    public static final double LINE_HANG = 2.2;
    public static final float MIN_ROPE = 1.0F;
    public static final float CLOUD_FALL_MULTIPLIER = 0.2F;
    private static final double SLACK = 4.0;
    private static final double RIDE_REACH = 6.0;
    private static final double HOOK_CLEARANCE = 0.75;
    private static final double DROP_BACK = 0.3;
    private static final double TAUT = 1.0E-3;

    private SkyHooks() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(SkyHooks::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(HookPayload.TYPE, HookPayload.STREAM_CODEC, SkyHooks::handle);
    }

    private static void handle(HookPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case RELEASE -> release(player);
                case ROPE -> setRope(player, payload.rope());
                case RIDE -> ride(player, payload.from(), payload.to());
            }
        }
    }

    public static boolean wearingHarness(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).is(SliItems.HARNESS.get()) || CuriosSlots.wearing(player, SliItems.HARNESS.get());
    }

    public static Clip clip(Player player) {
        return player.getData(SliData.CLIP);
    }

    public static boolean clipped(Player player) {
        return clip(player).clipped();
    }

    private static void set(Player player, Clip clip) {
        if (!clip(player).equals(clip)) {
            player.setData(SliData.CLIP, clip);
        }
    }

    public static Vec3 anchor(BlockPos hook) {
        return Vec3.atCenterOf(hook);
    }

    public static Vec3 harnessPoint(Entity entity) {
        return entity.position().add(0.0, HARNESS_HEIGHT, 0.0);
    }

    public static Vec3 constrain(Vec3 harness, Vec3 anchor, double rope) {
        Vec3 offset = harness.subtract(anchor);
        double length = offset.length();
        return length <= rope + TAUT || length < 1.0E-6 ? harness : anchor.add(offset.scale(rope / length));
    }

    public static double distanceToLine(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 closest = a.add(b.subtract(a).scale(ZiplineRide.closest(a, b, point)));
        return closest.distanceTo(point);
    }

    public static Optional<SkyHookBlockEntity> hook(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SkyHookBlockEntity hook ? Optional.of(hook) : Optional.empty();
    }

    public static boolean linked(Level level, BlockPos a, BlockPos b) {
        Optional<SkyHookBlockEntity> first = hook(level, a);
        Optional<SkyHookBlockEntity> second = hook(level, b);
        return first.isPresent() && second.isPresent() && first.get().linkedTo(b) && second.get().linkedTo(a);
    }

    public static void tell(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable(key, args));
    }

    public static void use(ServerPlayer player, BlockPos pos) {
        if (!wearingHarness(player)) {
            return;
        }
        Clip current = clip(player);
        if ((current.hanging() || current.riding()) && current.touches(pos)) {
            set(player, Clip.grabbing(pos));
            return;
        }
        if (current.touches(pos)) {
            return;
        }
        Optional<SkyHookBlockEntity> hook = hook(player.level(), pos);
        if (hook.isEmpty()) {
            return;
        }
        if (rideNearest(player, pos, hook.get())) {
            return;
        }
        float max = hookRope(player);
        if (max < MIN_ROPE) {
            tell(player, "sli.hook.no_rope");
            return;
        }
        set(player, Clip.hanging(pos, startRope(harnessPoint(player).distanceTo(anchor(pos)), max)));
    }

    private static boolean rideNearest(ServerPlayer player, BlockPos pos, SkyHookBlockEntity hook) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos other : hook.links()) {
            if (!linked(player.level(), pos, other)) {
                continue;
            }
            double distance = distanceToLine(harnessPoint(player), anchor(pos), anchor(other));
            if (distance < bestDistance) {
                best = other;
                bestDistance = distance;
            }
        }
        if (best == null) {
            return false;
        }
        set(player, Clip.riding(pos, best, startRope(bestDistance, lineRope(player))));
        return true;
    }

    public static float hookRope(Player player) {
        return Harness.length(player);
    }

    public static float lineRope(Player player) {
        return Math.max((float) HookPhysics.LINE_ROPE, Harness.length(player));
    }

    public static float maxRope(Player player, Clip clip) {
        return Math.max(MIN_ROPE, clip.riding() ? lineRope(player) : hookRope(player));
    }

    private static float startRope(double distance, float max) {
        return (float) Math.clamp(distance, MIN_ROPE, Math.max(MIN_ROPE, max));
    }

    public static boolean grounded(Player player) {
        return player.onGround() || CloudSupport.isSupported(player);
    }

    public static boolean detach(ServerPlayer player, BlockPos pos) {
        if (!clip(player).touches(pos)) {
            return false;
        }
        if (!grounded(player)) {
            tell(player, "sli.hook.ground");
            return false;
        }
        unclip(player);
        return true;
    }

    public static void release(ServerPlayer player) {
        Clip clip = clip(player);
        if (!clip.grabbing()) {
            return;
        }
        Optional<SkyHookBlockEntity> hook = hook(player.level(), clip.hook());
        if (hook.isEmpty()) {
            unclip(player);
            return;
        }
        if (hookRope(player) < MIN_ROPE && rideNearest(player, clip.hook(), hook.get())) {
            return;
        }
        set(player, Clip.hanging(clip.hook(), startRope(harnessPoint(player).distanceTo(anchor(clip.hook())), hookRope(player))));
    }

    public static void unclip(Player player) {
        if (clipped(player)) {
            set(player, Clip.NONE);
        }
    }

    public static void setRope(ServerPlayer player, float rope) {
        Clip clip = clip(player);
        if (!clip.hanging() && !clip.riding() || !Float.isFinite(rope)) {
            return;
        }
        set(player, clip.withRope(Math.clamp(rope, MIN_ROPE, maxRope(player, clip))));
    }

    public static boolean ride(ServerPlayer player, BlockPos from, BlockPos to) {
        if (!wearingHarness(player) || !linked(player.level(), from, to)) {
            return false;
        }
        Clip current = clip(player);
        double distance = distanceToLine(harnessPoint(player), anchor(from), anchor(to));
        if (current.sharesHook(from, to)) {
            if (distance > current.rope() + SLACK) {
                return false;
            }
            set(player, Clip.riding(from, to, current.rope()));
            return true;
        }
        if (distance > RIDE_REACH) {
            return false;
        }
        set(player, Clip.riding(from, to, startRope(distance, lineRope(player))));
        return true;
    }

    public static boolean holds(Player player, Clip clip) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || !wearingHarness(player)) {
            return false;
        }
        Level level = player.level();
        return switch (clip.kind()) {
            case NONE -> false;
            case HOOK -> hook(level, clip.hook()).isPresent()
                    && harnessPoint(player).distanceTo(anchor(clip.hook())) <= clip.rope() + SLACK;
            case GRAB -> hook(level, clip.hook()).isPresent()
                    && harnessPoint(player).distanceTo(anchor(clip.hook())) <= HookPhysics.GRAB_REACH + SLACK;
            case LINE -> linked(level, clip.hook(), clip.other())
                    && distanceToLine(harnessPoint(player), anchor(clip.hook()), anchor(clip.other())) <= clip.rope() + SLACK;
        };
    }

    public static Link link(Level level, BlockPos a, BlockPos b) {
        Optional<SkyHookBlockEntity> first = hook(level, a);
        Optional<SkyHookBlockEntity> second = hook(level, b);
        if (first.isEmpty() || second.isEmpty() || a.equals(b)) {
            return Link.MISSING;
        }
        if (first.get().tier().links() == 0 || second.get().tier().links() == 0) {
            return Link.COPPER;
        }
        if (first.get().linkedTo(b) || second.get().linkedTo(a)) {
            return Link.ALREADY;
        }
        if (first.get().full() || second.get().full()) {
            return Link.FULL;
        }
        if (anchor(a).distanceTo(anchor(b)) > span(first.get(), second.get())) {
            return Link.TOO_FAR;
        }
        if (!clear(level, a, b)) {
            return Link.BLOCKED;
        }
        first.get().addLink(b);
        second.get().addLink(a);
        return Link.LINKED;
    }

    public static int span(SkyHookBlockEntity first, SkyHookBlockEntity second) {
        return Math.min(first.tier().span(), second.tier().span());
    }

    public static boolean clear(Level level, BlockPos a, BlockPos b) {
        return obstruction(level, a, b).isEmpty();
    }

    public static Optional<Vec3> obstruction(Level level, BlockPos a, BlockPos b) {
        Vec3 start = anchor(a);
        Vec3 end = anchor(b);
        double length = start.distanceTo(end);
        if (length <= HOOK_CLEARANCE * 2.0) {
            return Optional.empty();
        }
        Vec3 dir = end.subtract(start).scale(1.0 / length);
        Vec3 from = start.add(dir.scale(HOOK_CLEARANCE));
        Vec3 to = end.subtract(dir.scale(HOOK_CLEARANCE));
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? Optional.empty() : Optional.of(hit.getLocation().subtract(dir.scale(DROP_BACK)));
    }

    public static boolean breakIfBlocked(ServerLevel level, BlockPos a, BlockPos b) {
        Optional<Vec3> cut = obstruction(level, a, b);
        if (cut.isEmpty()) {
            return false;
        }
        hook(level, a).ifPresent(hook -> hook.removeLink(b));
        hook(level, b).ifPresent(hook -> hook.removeLink(a));
        Vec3 at = cut.get();
        level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, new ItemStack(SliItems.TETHERING_CABLE.get())));
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Clip clip = clip(player);
            if (!clip.clipped()) {
                continue;
            }
            if (holds(player, clip)) {
                player.resetFallDistance();
            } else {
                unclip(player);
            }
        }
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive() || !clip(player).touches(event.getPos())
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SkyHookBlock)) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            detach(serverPlayer, event.getPos());
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && clipped(player)) {
            event.setCanceled(true);
            return;
        }
        if (CloudSupport.isSupported(event.getEntity())) {
            event.setDamageMultiplier(event.getDamageMultiplier() * CLOUD_FALL_MULTIPLIER);
        }
    }

    public enum Link {
        LINKED,
        MISSING,
        COPPER,
        ALREADY,
        FULL,
        TOO_FAR,
        BLOCKED
    }
}
