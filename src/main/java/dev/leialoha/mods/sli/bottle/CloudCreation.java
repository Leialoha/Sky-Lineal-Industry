package dev.leialoha.mods.sli.bottle;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.platform.CloudSupport;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.sky.CloudHomes;
import dev.leialoha.mods.sli.sky.CloudsDimension;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.visit.Visits;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.leialoha.mods.sli.flight.SkyFlight;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudCreation {
    public static final double LAUNCH_SPEED = 1.0;
    private static final double LAUNCH_START = 0.6;
    private static final double LAUNCH_ACCELERATION = 0.05;
    public static final int BOOST_CUTOFF = 4;
    public static final int FORM_DEPTH = 2;
    public static final int MISS_DEPTH = 8;
    public static final int APEX_TIMEOUT = 300;
    public static final int STALL_TICKS = 40;
    private static final int SLOW_FALL_DURATION = 100;
    private static final int FALL_BACK_TIMEOUT = 20 * 60;
    private static final double STALL_SPEED = 0.01;
    private static final double LANDING_HEIGHT = 64.0;
    private static final double CLOUD_SEARCH = 48.0;
    public static final int CLOUD_GAP = CloudAccess.MARGIN * 2;
    private static final int CELL = (int) CloudLayout.CELL_SIZE;
    public static final double ARRIVAL_DROP = 16.0;
    private static final double VISIT_RISE = 24.0;
    private static final int SWIRL_POINTS = 6;
    private static final float SWIRL_RADIUS = 4.0F;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private CloudCreation() {
    }

    public enum Phase {
        LAUNCHING,
        FORMING,
        FALLING_BACK
    }

    public enum Mode {
        CREATE,
        TRAVEL
    }

    public static Optional<Mode> mode(UUID player) {
        Session session = SESSIONS.get(player);
        return session == null ? Optional.empty() : Optional.of(session.mode);
    }

    public static Optional<Phase> phase(UUID player) {
        Session session = SESSIONS.get(player);
        return session == null ? Optional.empty() : Optional.of(session.phase);
    }

    public static Optional<CloudPlatformEntity> forming(UUID player) {
        Session session = SESSIONS.get(player);
        return session == null || session.mode != Mode.CREATE ? Optional.empty() : Optional.ofNullable(session.platform);
    }

    public static boolean start(ServerPlayer player, InteractionHand hand) {
        if (atCloudHeight(player)) {
            return refuse(player, "at_cloud_height");
        }
        if (!canLaunch(player)) {
            return false;
        }
        boolean tookBottle = !player.hasInfiniteMaterials();
        player.getItemInHand(hand).consume(1, player);
        launch(player, tookBottle);
        return true;
    }

    public static boolean startWithoutBottle(ServerPlayer player) {
        if (!canLaunch(player)) {
            return false;
        }
        launch(player, false);
        return true;
    }

    public static boolean canVisit(ServerPlayer player) {
        if (SESSIONS.containsKey(player.getUUID())) {
            return refuse(player, "already_launching");
        }
        return openSkyAbove(player) || refuse(player, "no_sky");
    }

    public static void visit(ServerPlayer player, UUID host, ServerLevel destination, @Nullable BlockPos anchor) {
        player.stopRiding();
        SkyHooks.unclip(player);
        start(player, new Session(player.getUUID(), player.level(), player.getY(), host, destination, anchor));
    }

    public static void leave(ServerPlayer player) {
        visit(player, player.getUUID(), player.level(), null);
    }

    public static boolean atCloudHeight(Entity player) {
        return player.getY() >= SliServerConfig.skyHeight();
    }

    private static boolean canLaunch(ServerPlayer player) {
        UUID owner = player.getUUID();
        if (SESSIONS.containsKey(owner)) {
            return refuse(player, "already_launching");
        }
        if (IslandJobs.busy(owner)) {
            return refuse(player, "busy");
        }
        if (!openSkyAbove(player)) {
            return refuse(player, "no_sky");
        }
        if (target(player).isPresent() || home(player).isPresent()) {
            return true;
        }
        if (CloudsDimension.is(player.level())) {
            return refuse(player, "not_here");
        }
        try {
            CloudLayout layout = layout(player.level(), owner);
            return !crowded(player.level(), owner, layout, CloudPlatforms.anchorFor(player.getX(), player.getY(), player.getZ())) || refuse(player, "too_close");
        } catch (IOException | RuntimeException exception) {
            SkyLinealIndustry.LOGGER.error("Could not read the saved island of {}", owner, exception);
            return true;
        }
    }

    private static Optional<CloudHomes.Home> home(ServerPlayer player) {
        return CloudHomes.get(player.level().getServer()).find(player.getUUID());
    }

    private static void launch(ServerPlayer player, boolean tookBottle) {
        ServerLevel level = player.level();
        UUID owner = player.getUUID();
        CloudPlatformEntity target = target(player).orElse(null);
        BlockPos home = target == null ? home(player).map(CloudHomes.Home::anchor).orElse(null) : null;
        if (target != null || home != null) {
            ReturnPoint.save(player);
        }
        Visits.end(player);
        start(player, new Session(owner, level, player.getY(), tookBottle, target, home));
    }

    private static Optional<CloudPlatformEntity> target(ServerPlayer player) {
        List<CloudPlatformEntity> near = CloudPlatforms.all(player.level()).stream()
                .filter(platform -> !platform.isRemoved() && !platform.fading() && withinReach(player, platform))
                .toList();
        return near.stream()
                .filter(platform -> platform.owner().filter(player.getUUID()::equals).isPresent())
                .findFirst()
                .or(() -> near.stream()
                        .filter(platform -> platform.guard().owner().filter(owner -> !owner.equals(player.getUUID())).isPresent())
                        .filter(platform -> platform.surfaceY() > player.getY() && CloudAccess.of(player, platform).allows(Access.VISIT))
                        .min(Comparator.comparingDouble(platform -> platform.position().subtract(player.position()).horizontalDistanceSqr())));
    }

    private static CloudLayout layout(ServerLevel level, UUID owner) throws IOException {
        return Islands.load(level, owner)
                .map(SavedIsland::layout)
                .filter(saved -> !saved.cells().isEmpty())
                .orElseGet(() -> CloudLayout.generate(level.getSeed(), owner));
    }

    private static boolean crowded(ServerLevel level, UUID owner, CloudLayout layout, BlockPos anchor) {
        return CloudPlatforms.all(level).stream()
                .filter(cloud -> !cloud.isRemoved() && !cloud.fading() && cloud.guard().owner().filter(owner::equals).isEmpty())
                .anyMatch(cloud -> tooClose(layout, anchor, cloud.layout(), cloud.anchor()));
    }

    private static boolean tooClose(CloudLayout layout, BlockPos anchor, CloudLayout other, BlockPos otherAnchor) {
        for (CloudLayout.Cell a : layout.cells()) {
            int x = anchor.getX() + a.x() * CELL;
            int z = anchor.getZ() + a.z() * CELL;
            for (CloudLayout.Cell b : other.cells()) {
                if (Math.abs(x - otherAnchor.getX() - b.x() * CELL) < CLOUD_GAP + CELL && Math.abs(z - otherAnchor.getZ() - b.z() * CELL) < CLOUD_GAP + CELL) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean withinReach(ServerPlayer player, CloudPlatformEntity platform) {
        AABB reach = platform.layoutBounds().inflate(CLOUD_SEARCH, 0.0, CLOUD_SEARCH);
        return reach.contains(player.getX(), platform.getY(), player.getZ());
    }

    private static void start(ServerPlayer player, Session session) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 20, 0.4, 0.1, 0.4, 0.05);
        SESSIONS.put(session.owner, session);
        SkyFlight.grant(player, SkyFlight.LAUNCH);
    }

    private static boolean refuse(ServerPlayer player, String reason) {
        player.sendOverlayMessage(Component.translatable("sli.cloud_in_a_bottle." + reason));
        return false;
    }

    private static MobEffectInstance hidden(Holder<MobEffect> effect, int duration, int amplifier) {
        return new MobEffectInstance(effect, duration, amplifier, false, false, false);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        for (Session session : new ArrayList<>(SESSIONS.values())) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(session.owner);
            if (player == null || player.level() != session.level) {
                abandon(session, player);
            } else {
                tick(session, player);
            }
        }
    }

    private static void tick(Session session, ServerPlayer player) {
        session.ticks++;
        double rise = player.getY() - session.lastY;
        session.lastY = player.getY();
        int skyHeight = SliServerConfig.skyHeight();
        switch (session.phase) {
            case LAUNCHING -> {
                if (session.mode == Mode.TRAVEL) {
                    travelling(session, player, rise, skyHeight);
                } else {
                    launching(session, player, rise, skyHeight);
                }
            }
            case FORMING -> forming(session, player);
            case FALLING_BACK -> {
                if (player.onGround() || player.isInWater() || session.ticks > FALL_BACK_TIMEOUT) {
                    land(session, player);
                }
            }
        }
    }

    public static boolean boosting(UUID owner) {
        Session session = SESSIONS.get(owner);
        return session != null && session.boosting;
    }

    private static boolean boosting(Session session, ServerPlayer player, double rise, double cutoff) {
        if (!session.boosting) {
            return false;
        }
        session.stalled = rise < STALL_SPEED ? session.stalled + 1 : 0;
        if (player.getY() >= cutoff) {
            endBoost(session, player);
            session.ticks = 0;
            return false;
        }
        push(session, player);
        return true;
    }

    private static void push(Session session, ServerPlayer player) {
        session.speed = Math.min(LAUNCH_SPEED, session.speed + LAUNCH_ACCELERATION);
        SkyFlight.lift(player, session.speed);
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
    }

    private static void endBoost(Session session, @Nullable ServerPlayer player) {
        session.boosting = false;
        if (player != null) {
            SkyFlight.revoke(player, SkyFlight.LAUNCH);
        }
    }

    private static void crossing(Session session, ServerPlayer player, double rise, int skyHeight) {
        if (boosting(session, player, rise, session.visiting() ? Math.max(skyHeight, session.startY + VISIT_RISE) : skyHeight + BOOST_CUTOFF)) {
            if (session.stalled > STALL_TICKS) {
                missed(session, player);
            }
            return;
        }
        CloudHomes.Home own = session.visiting() ? null : home(player).orElse(null);
        ServerLevel clouds = own == null ? session.destination : player.level().getServer().getLevel(own.dimension());
        BlockPos home = session.visiting() ? session.home : own == null ? null : own.anchor();
        if (clouds == null || home == null) {
            missed(session, player);
            return;
        }
        double x = home.getX() + CloudLayout.CELL_SIZE / 2.0;
        double z = home.getZ() + CloudLayout.CELL_SIZE / 2.0;
        clouds.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(home), 2);
        clouds.getChunkAt(home);
        double y = Math.max(home.getY(), clouds.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z))) + ARRIVAL_DROP;
        TeleportTransition arrival = new TeleportTransition(clouds, new Vec3(x, y, z), Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING);
        if (player.teleport(arrival) == null) {
            missed(session, player);
            return;
        }
        session.level = clouds;
        session.home = home;
        session.crossed = true;
        session.lastY = y;
        session.ticks = 0;
        player.resetFallDistance();
        player.addEffect(hidden(MobEffects.SLOW_FALLING, APEX_TIMEOUT + SLOW_FALL_DURATION, 0));
        clouds.playSound(null, x, y, z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    private static void arriving(Session session, ServerPlayer player) {
        if (!player.connection.hasClientLoaded()) {
            session.ticks = 0;
        }
        session.platform = CloudPlatforms.all(session.level).stream()
                .filter(platform -> platform.owner().filter(session.target::equals).isPresent())
                .findFirst()
                .orElse(null);
        if (session.platform != null || session.ticks <= APEX_TIMEOUT && player.getY() >= session.home.getY() - MISS_DEPTH) {
            return;
        }
        if (!session.visiting() && session.level.areEntitiesLoaded(ChunkPos.pack(session.home))) {
            CloudHomes.get(session.level.getServer()).forget(session.owner, new CloudHomes.Home(session.level.dimension(), session.home));
            session.lost = true;
        }
        missed(session, player);
        if (session.lost) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FALL_BACK_TIMEOUT, 0, false, false, true));
        }
    }

    private static void travelling(Session session, ServerPlayer player, double rise, int skyHeight) {
        if ((session.home != null || session.visiting()) && !session.crossed) {
            crossing(session, player, rise, skyHeight);
            return;
        }
        if (session.platform == null && session.crossed) {
            arriving(session, player);
            return;
        }
        CloudPlatformEntity target = session.platform;
        if (target == null || target.isRemoved()) {
            finish(session, player, false);
            Visits.goHome(player);
            return;
        }
        if (onTheCloud(player, target)) {
            finish(session, player, true);
            return;
        }
        if (boosting(session, player, rise, Math.max(skyHeight, target.surfaceY()) + BOOST_CUTOFF)) {
            if (session.stalled > STALL_TICKS) {
                missed(session, player);
            }
            return;
        }
        if (!hasOurEffect(player, MobEffects.SLOW_FALLING)) {
            player.addEffect(hidden(MobEffects.SLOW_FALLING, APEX_TIMEOUT + SLOW_FALL_DURATION, 0));
        }
        if (session.ticks > APEX_TIMEOUT || player.getY() < target.surfaceY() - MISS_DEPTH && rise < 0.0) {
            missed(session, player);
        }
    }

    private static void missed(Session session, ServerPlayer player) {
        finish(session, player, false);
        CloudBoots.fellFromTheClouds(player);
        Visits.goHome(player);
    }

    private static void launching(Session session, ServerPlayer player, double rise, int skyHeight) {
        if (boosting(session, player, rise, skyHeight + BOOST_CUTOFF)) {
            if (session.stalled > STALL_TICKS) {
                fallBack(session, player);
            }
            return;
        }
        if (player.getY() >= skyHeight && rise <= 0.0 && tryForm(session, player)) {
            return;
        }
        if (session.ticks > APEX_TIMEOUT || player.getY() < skyHeight && rise < 0.0) {
            fallBack(session, player);
        }
    }

    private static boolean tryForm(Session session, ServerPlayer player) {
        ServerLevel level = session.level;
        int surface = Mth.floor(player.getY()) - FORM_DEPTH;
        BlockPos anchor = CloudPlatforms.anchorFor(player.getX(), surface - CloudLayout.THICKNESS, player.getZ());
        CloudLayout generated = CloudLayout.generate(level.getSeed(), session.owner);
        if (session.layout == null) {
            try {
                session.layout = layout(level, session.owner);
            } catch (IOException | RuntimeException exception) {
                SkyLinealIndustry.LOGGER.error("Could not read the saved island of {}", session.owner, exception);
                return false;
            }
        }
        if (crowded(level, session.owner, session.layout, anchor)) {
            return refuse(player, "too_close");
        }
        if (!spaceIsClear(level, session.layout, anchor, Mth.floor(player.getY()) + 1)) {
            return false;
        }
        CloudPlatforms.Outcome outcome = CloudPlatforms.place(level, session.owner, generated, anchor.getX(), anchor.getY() - CloudLayout.THICKNESS, anchor.getZ());
        if (!outcome.succeeded()) {
            return false;
        }
        session.platform = outcome.platform();
        session.platform.startForming();
        session.phase = Phase.FORMING;
        session.ticks = 0;
        player.addEffect(hidden(MobEffects.SLOW_FALLING, SLOW_FALL_DURATION, 0));
        level.playSound(null, anchor.getX(), anchor.getY(), anchor.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.4F);
        return true;
    }

    public static boolean spaceIsClear(ServerLevel level, CloudLayout layout, BlockPos anchor, int top) {
        int cell = (int) CloudLayout.CELL_SIZE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (CloudLayout.Cell c : layout.cells()) {
            for (int dx = 0; dx < cell; dx++) {
                for (int dz = 0; dz < cell; dz++) {
                    for (int y = anchor.getY() - 1; y <= top; y++) {
                        pos.set(anchor.getX() + c.x() * cell + dx, y, anchor.getZ() + c.z() * cell + dz);
                        if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private static void forming(Session session, ServerPlayer player) {
        CloudPlatformEntity platform = session.platform;
        if (session.ticks <= CloudPlatformEntity.FORMING_TICKS) {
            swirl(session.level, platform, session.ticks);
        }
        if (onTheCloud(player, platform)) {
            finish(session, player, true);
            return;
        }
        if (platform.isRemoved() || player.getY() < platform.surfaceY() - MISS_DEPTH || session.ticks > APEX_TIMEOUT) {
            fallBack(session, player);
        }
    }

    public static boolean openSkyAbove(Entity player) {
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        return player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, eyes.getX(), eyes.getZ()) <= eyes.getY();
    }

    public static boolean onACloud(Entity player) {
        if (CloudSupport.isSupported(player)) {
            return true;
        }
        AABB around = player.getBoundingBox().inflate(CLOUD_SEARCH, LANDING_HEIGHT, CLOUD_SEARCH).expandTowards(0.0, -LANDING_HEIGHT/2 - 1.0, 0.0);
        for (CloudPlatformEntity platform : player.level().getEntitiesOfClass(CloudPlatformEntity.class, around)) {
            if (aboveTheCloud(player, platform)) {
                return true;
            }
        }
        return false;
    }

    private static boolean aboveTheCloud(Entity player, CloudPlatformEntity platform) {
        return player.getY() >= platform.surfaceY() - 0.01
                && platform.layoutBounds().expandTowards(0.0, LANDING_HEIGHT, 0.0).inflate(1.0, 0.0, 1.0).contains(player.position());
    }

    private static boolean onTheCloud(ServerPlayer player, CloudPlatformEntity platform) {
        if (platform.isRemoved()) {
            return false;
        }
        if (CloudSupport.isSupported(player)) {
            return true;
        }
        return player.onGround() && aboveTheCloud(player, platform);
    }

    private static void swirl(ServerLevel level, CloudPlatformEntity platform, int tick) {
        float progress = (float) tick / CloudPlatformEntity.FORMING_TICKS;
        float radius = SWIRL_RADIUS * (1.0F - progress) + 0.5F;
        double y = platform.surfaceY() - 0.2;
        for (int i = 0; i < SWIRL_POINTS; i++) {
            float angle = tick * 0.35F + i * Mth.TWO_PI / SWIRL_POINTS;
            double x = platform.getX() + Mth.cos(angle) * radius;
            double z = platform.getZ() + Mth.sin(angle) * radius;
            level.sendParticles(ParticleTypes.CLOUD, x, y, z, 0, -Mth.cos(angle), 0.0, -Mth.sin(angle), 0.08);
        }
    }

    private static void fallBack(Session session, ServerPlayer player) {
        endBoost(session, player);
        removeOurEffect(player, MobEffects.SLOW_FALLING);
        dissolve(session);
        session.phase = Phase.FALLING_BACK;
        session.ticks = 0;
    }

    private static void land(Session session, ServerPlayer player) {
        windBurst(player);
        player.resetFallDistance();
        finish(session, player, false);
    }

    public static void windBurst(ServerPlayer player) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, player.getX(), player.getY(), player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Session session = SESSIONS.get(player.getUUID());
            if (session != null && session.phase == Phase.FALLING_BACK) {
                event.setCanceled(true);
                land(session, player);
            }
        }
    }

    @SubscribeEvent
    static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Session session = SESSIONS.get(event.getEntity().getUUID());
        if (session != null && event.getEntity() instanceof ServerPlayer player) {
            abandon(session, player);
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Session session = SESSIONS.remove(player.getUUID());
            if (session != null) {
                endBoost(session, player);
                removeOurEffect(player, MobEffects.SLOW_FALLING);
                dissolve(session);
                if (session.tookBottle) {
                    drop(player, session.bottleBack(false));
                }
            }
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        for (Session session : new ArrayList<>(SESSIONS.values())) {
            abandon(session, event.getServer().getPlayerList().getPlayer(session.owner));
        }
    }

    private static void abandon(Session session, @Nullable ServerPlayer player) {
        if (session.phase != Phase.FALLING_BACK) {
            dissolve(session);
        }
        finish(session, player, false);
    }

    private static void dissolve(Session session) {
        if (session.mode != Mode.CREATE) {
            return;
        }
        CloudPlatformEntity platform = session.platform;
        session.platform = null;
        if (platform == null || platform.isRemoved()) {
            return;
        }
        IslandJobs.finish(session.owner);
        CloudPlatforms.Outcome outcome = CloudPlatforms.dissolve(platform, SliServerConfig.skyHeight());
        if (outcome.succeeded()) {
            IslandJobs.finish(session.owner);
        } else {
            SkyLinealIndustry.LOGGER.warn("Could not dissolve the failed cloud of {}: {}", session.owner, outcome.problem());
        }
    }

    private static void finish(Session session, @Nullable ServerPlayer player, boolean success) {
        SESSIONS.remove(session.owner);
        if (player == null) {
            return;
        }
        endBoost(session, player);
        removeOurEffect(player, MobEffects.SLOW_FALLING);
        if (success) {
            if (session.visiting() && session.target.equals(session.owner)) {
                Visits.end(player);
            }
            //? if >=26.4 {
            /*player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOL.placeSound().orElseThrow(), SoundSource.PLAYERS, 1.0F, 0.8F);
            *///?} else {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
            //?}
        }
        if (session.tookBottle) {
            give(player, session.bottleBack(success));
        }
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            drop(player, stack);
        }
    }

    private static void drop(ServerPlayer player, ItemStack stack) {
        player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack));
    }

    private static boolean hasOurEffect(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance instance = player.getEffect(effect);
        return instance != null && !instance.isVisible() && !instance.showIcon();
    }

    private static void removeOurEffect(ServerPlayer player, Holder<MobEffect> effect) {
        if (hasOurEffect(player, effect)) {
            player.removeEffect(effect);
        }
    }

    private static final class Session {
        final UUID owner;
        ServerLevel level;
        final boolean tookBottle;
        final Mode mode;
        Phase phase = Phase.LAUNCHING;
        double lastY;
        int ticks;
        int stalled;
        boolean boosting = true;
        double speed = LAUNCH_START;
        @Nullable CloudPlatformEntity platform;
        @Nullable CloudLayout layout;
        @Nullable BlockPos home;
        boolean crossed;
        final double startY;
        final UUID target;
        final @Nullable ServerLevel destination;
        boolean lost;

        Session(UUID owner, ServerLevel level, double lastY, boolean tookBottle, @Nullable CloudPlatformEntity target, @Nullable BlockPos home) {
            this.owner = owner;
            this.level = level;
            this.lastY = lastY;
            this.tookBottle = tookBottle;
            this.mode = target == null && home == null ? Mode.CREATE : Mode.TRAVEL;
            this.home = home;
            this.platform = target;
            this.startY = lastY;
            this.target = owner;
            this.destination = null;
        }

        Session(UUID owner, ServerLevel level, double lastY, UUID host, ServerLevel destination, @Nullable BlockPos anchor) {
            this.owner = owner;
            this.level = level;
            this.lastY = lastY;
            this.tookBottle = false;
            this.mode = Mode.TRAVEL;
            this.home = anchor;
            this.startY = lastY;
            this.target = host;
            this.destination = destination;
        }

        boolean visiting() {
            return this.destination != null;
        }

        ItemStack bottleBack(boolean success) {
            boolean unused = !success && (this.mode == Mode.CREATE || this.lost);
            return new ItemStack(unused ? SliItems.CLOUD_IN_A_BOTTLE.get() : Items.GLASS_BOTTLE);
        }
    }
}
