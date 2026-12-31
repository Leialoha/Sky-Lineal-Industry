package dev.leialoha.mods.sli.sky;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.access.Access;
import dev.leialoha.mods.sli.access.ChanneledWindsBlockEntity;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.GuestLists;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.island.IslandCapture;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import dev.leialoha.mods.sli.weight.CloudGravity;
import dev.leialoha.mods.sli.wind.WindNetworks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudMoves {
    public static final int COUNTDOWN_TICKS = 20 * 10;
    public static final int WIND = 8;
    private static final int CHECK_TICKS = 20;
    private static final int LOAD_TIMEOUT = 20 * 30;
    private static final int SETTLE_TICKS = 100;
    private static final double SETTLE_DROP = 0.6;
    private static final double SETTLE_DEPTH = 24.0;
    private static final double SETTLE_REACH = 1.5;
    private static final int CELL = (int) CloudLayout.CELL_SIZE;

    private static final Map<UUID, Move> MOVES = new LinkedHashMap<>();
    private static final Map<UUID, Settling> SETTLING = new HashMap<>();

    private CloudMoves() {
    }

    public static int secondsLeft(UUID owner) {
        Move move = MOVES.get(owner);
        return move == null ? 0 : Math.max(1, Mth.positiveCeilDiv(Math.max(0, move.ticks), 20));
    }

    public static Component start(ServerPlayer owner, BlockPos winds) {
        ServerLevel level = owner.level();
        ServerLevel to = CloudsDimension.is(level) ? level.getServer().overworld() : CloudsDimension.get(level.getServer());
        CloudPlatformEntity cloud = cloudAt(level, owner.getUUID(), winds).orElse(null);
        if (MOVES.containsKey(owner.getUUID())) {
            return Component.empty();
        }
        if (to == null || cloud == null || level != level.getServer().overworld() && !CloudsDimension.is(level)) {
            return Component.translatable("sli.move.no_cloud");
        }
        if (CloudsDimension.is(to) && CloudHomes.get(level.getServer()).find(owner.getUUID()).filter(CloudHomes.Home::inTheClouds).isPresent()) {
            return Component.translatable("sli.move.already_there");
        }
        Move move = new Move(owner.getUUID(), level, to, winds.immutable(), cloud);
        Component problem = move.check(owner);
        if (problem != null) {
            return problem;
        }
        MOVES.put(owner.getUUID(), move);
        move.show();
        level.playSound(null, winds, SoundEvents.BREEZE_INHALE, SoundSource.BLOCKS, 1.0F, 0.7F);
        return Component.empty();
    }

    public static void cancel(UUID owner) {
        Move move = MOVES.remove(owner);
        if (move != null) {
            move.bar.removeAllPlayers();
        }
    }

    public static void settle(ServerPlayer player, Vec3 at) {
        SETTLING.put(player.getUUID(), new Settling(player.level(), at));
    }

    private static Optional<CloudPlatformEntity> cloudAt(ServerLevel level, UUID owner, BlockPos pos) {
        return CloudPlatforms.all(level).stream()
                .filter(cloud -> !cloud.isRemoved() && !cloud.fading() && cloud.owner().filter(owner::equals).isPresent())
                .filter(cloud -> cloud.owns(pos) || cloud.islands().stream().anyMatch(island -> island.owns(pos)))
                .findFirst();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Move move : List.copyOf(MOVES.values())) {
            move.tick(event.getServer());
        }
        Iterator<Map.Entry<UUID, Settling>> settling = SETTLING.entrySet().iterator();
        while (settling.hasNext()) {
            Map.Entry<UUID, Settling> entry = settling.next();
            if (!entry.getValue().hold(event.getServer().getPlayerList().getPlayer(entry.getKey()))) {
                settling.remove();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        List.copyOf(MOVES.keySet()).forEach(CloudMoves::cancel);
        SETTLING.clear();
    }

    private static final class Move {
        private final UUID owner;
        private final ServerLevel from;
        private final ServerLevel to;
        private final BlockPos winds;
        private final CloudPlatformEntity cloud;
        private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        private int ticks = COUNTDOWN_TICKS;
        private List<BlockPos> blocks = List.of();
        private List<IslandCapture.Footprint> footprints = List.of();
        private boolean ready;

        Move(UUID owner, ServerLevel from, ServerLevel to, BlockPos winds, CloudPlatformEntity cloud) {
            this.owner = owner;
            this.from = from;
            this.to = to;
            this.winds = winds;
            this.cloud = cloud;
        }

        void tick(MinecraftServer server) {
            this.ticks--;
            if (this.ticks > 0 && this.ticks % CHECK_TICKS != 0 || this.ticks < 0 && this.ticks % CHECK_TICKS != 0) {
                return;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(this.owner);
            Component problem = this.check(player);
            if (problem == null && this.ticks <= -LOAD_TIMEOUT) {
                problem = Component.translatable("sli.move.not_loaded");
            }
            if (problem != null) {
                cancel(this.owner);
                SkyLinealIndustry.LOGGER.debug("The cloud of {} did not move, countdown at {} ticks: {}", this.owner, this.ticks, problem.getString());
                if (player != null) {
                    player.sendSystemMessage(Component.translatable("sli.move.stopped", problem));
                    GuestLists.send(player, problem);
                }
                return;
            }
            this.show();
            if (this.ticks <= 0 && this.ready) {
                cancel(this.owner);
                this.carry();
            }
        }

        @Nullable Component check(@Nullable ServerPlayer player) {
            this.ready = false;
            if (this.cloud.isRemoved() || this.cloud.fading()) {
                return Component.translatable("sli.move.no_cloud");
            }
            if (IslandJobs.busy(this.owner) || this.cloud.loading()) {
                return Component.translatable("sli.island.refused.busy");
            }
            if (!this.from.isLoaded(this.winds) || !(this.from.getBlockEntity(this.winds) instanceof ChanneledWindsBlockEntity)) {
                return Component.translatable("sli.move.no_block");
            }
            if (WindNetworks.supply(this.from, this.winds) != WindNetworks.Supply.POWERED || WindNetworks.network(this.from, this.winds).spare() < WIND) {
                return Component.translatable("sli.move.no_wind", WIND);
            }
            this.footprints = CloudCondensers.footprints(this.cloud);
            IslandCapture.Result capture = IslandCapture.capture(this.from, this.footprints, this.cloud.anchor(), SliServerConfig.skyHeight());
            if (!capture.accepted()) {
                if (player != null) {
                    player.sendSystemMessage(CloudPlatforms.refused(capture).refusal());
                }
                return Component.translatable("sli.move.see_chat");
            }
            this.blocks = capture.blocks();
            this.ready = this.load();
            return this.ready ? this.obstruction() : null;
        }

        private boolean load() {
            Set<ChunkPos> chunks = new LinkedHashSet<>();
            this.blocks.forEach(pos -> chunks.add(ChunkPos.containing(pos)));
            AABB bounds = this.cloud.layoutBounds();
            addChunks(chunks, bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ);
            for (IslandCapture.Footprint footprint : this.footprints) {
                for (CloudLayout.Cell cell : footprint.layout().cells()) {
                    double x = footprint.anchor().getX() + cell.x() * CELL;
                    double z = footprint.anchor().getZ() + cell.z() * CELL;
                    addChunks(chunks, x, z, x + CELL, z + CELL);
                }
            }
            boolean loaded = true;
            for (ChunkPos chunk : chunks) {
                this.to.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
                loaded &= this.to.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != null && this.to.areEntitiesLoaded(chunk.pack());
            }
            return loaded;
        }

        private static void addChunks(Set<ChunkPos> chunks, double minX, double minZ, double maxX, double maxZ) {
            for (int x = SectionPos.blockToSectionCoord(minX); x <= SectionPos.blockToSectionCoord(maxX); x++) {
                for (int z = SectionPos.blockToSectionCoord(minZ); z <= SectionPos.blockToSectionCoord(maxZ); z++) {
                    chunks.add(new ChunkPos(x, z));
                }
            }
        }

        private @Nullable Component obstruction() {
            for (BlockPos pos : this.blocks) {
                if (!this.to.isInsideBuildHeight(pos)) {
                    return Component.translatable("sli.move.too_high");
                }
                if (!this.to.getBlockState(pos).isAir()) {
                    return blocked(pos);
                }
            }
            List<CloudPlatformEntity> others = CloudPlatforms.all(this.to);
            for (IslandCapture.Footprint footprint : this.footprints) {
                BlockPos anchor = footprint.anchor();
                for (CloudLayout.Cell cell : footprint.layout().cells()) {
                    BlockPos corner = anchor.offset(cell.x() * CELL, -1, cell.z() * CELL);
                    for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(CELL - 1, 0, CELL - 1))) {
                        if (!this.to.getBlockState(pos).isAir()) {
                            return blocked(pos);
                        }
                        for (CloudPlatformEntity other : others) {
                            if (Math.abs(other.anchor().getY() - anchor.getY()) < 2 && other.covers(other.cellAt(pos.getX(), pos.getZ()))) {
                                return blocked(pos);
                            }
                        }
                    }
                }
            }
            return null;
        }

        private static Component blocked(BlockPos pos) {
            return Component.translatable("sli.move.blocked", pos.toShortString());
        }

        void show() {
            int seconds = secondsLeftOf(this.ticks);
            this.bar.setName(Component.translatable(CloudsDimension.is(this.to) ? "sli.move.to_clouds" : "sli.move.to_overworld", seconds));
            this.bar.setProgress(Math.clamp((float) this.ticks / COUNTDOWN_TICKS, 0.0F, 1.0F));
            Set<ServerPlayer> watching = new HashSet<>(this.riders());
            ServerPlayer player = this.from.getServer().getPlayerList().getPlayer(this.owner);
            if (player != null) {
                watching.add(player);
            }
            for (ServerPlayer seeing : List.copyOf(this.bar.getPlayers())) {
                if (!watching.contains(seeing)) {
                    this.bar.removePlayer(seeing);
                }
            }
            watching.forEach(this.bar::addPlayer);
        }

        private static int secondsLeftOf(int ticks) {
            return Mth.positiveCeilDiv(Math.max(0, ticks), 20);
        }

        private List<ServerPlayer> riders() {
            Set<BlockPos> island = new HashSet<>(this.blocks);
            List<AABB> above = this.cloud.landingAreas();
            List<ServerPlayer> riders = new ArrayList<>();
            for (ServerPlayer player : this.from.players()) {
                if (!player.isAlive() || player.isSpectator() || CloudAccess.of(player, this.cloud) == Access.NONE) {
                    continue;
                }
                if (above.stream().anyMatch(area -> area.contains(player.position())) || island.contains(player.getOnPos())
                        || SkyHooks.clipped(player) && island.contains(SkyHooks.clip(player).hook())) {
                    riders.add(player);
                }
            }
            return riders;
        }

        private void carry() {
            BlockPos anchor = this.cloud.anchor();
            List<ServerPlayer> riders = this.riders();
            SavedIsland island = Islands.snapshot(this.from, this.cloud.rootLayout(), anchor, this.blocks);
            CloudPlatformEntity moved = CloudPlatforms.spawn(this.to, this.owner, this.cloud.rootLayout(), this.cloud.getX(), this.cloud.getY(), this.cloud.getZ());
            moved.restoreGrowth(this.cloud.grown());
            moved.restoreDensity(this.cloud.familyDensity());
            moved.allowWithoutWind(CloudPlatformEntity.RETURN_TICKS);
            moved.syncIslands();
            for (SavedIsland.Entry entry : island.blocks()) {
                Islands.restoreQuietly(this.to, entry, anchor.offset(entry.offset()));
            }
            CloudCondensers.settle(this.to, this.blocks);
            CloudGravity.queueAll(this.to, this.blocks);
            for (ServerPlayer rider : riders) {
                this.bring(rider);
            }
            for (BlockPos pos : this.blocks) {
                Islands.removeQuietly(this.from, pos);
            }
            this.cloud.discard();
            for (ServerLevel level : List.of(this.from, this.to)) {
                level.playSound(null, anchor, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 2.0F, 0.6F);
                level.sendParticles(ParticleTypes.CLOUD, anchor.getX(), anchor.getY(), anchor.getZ(), 80, 4.0, 0.5, 4.0, 0.05);
            }
        }

        private void bring(ServerPlayer rider) {
            Vec3 at = rider.position();
            rider.closeContainer();
            rider.resetFallDistance();
            if (rider.teleport(new TeleportTransition(this.to, at, Vec3.ZERO, rider.getYRot(), rider.getXRot(), TeleportTransition.DO_NOTHING)) != null) {
                settle(rider, at);
            }
        }
    }

    private static final class Settling {
        private final ServerLevel level;
        private final Vec3 at;
        private int ticks;

        Settling(ServerLevel level, Vec3 at) {
            this.level = level;
            this.at = at;
        }

        boolean hold(@Nullable ServerPlayer player) {
            if (player == null || !player.isAlive() || player.level() != this.level) {
                return false;
            }
            if (!player.connection.hasClientLoaded()) {
                return true;
            }
            double drop = this.at.y - player.getY();
            if (drop > SETTLE_DROP && drop < SETTLE_DEPTH && Math.abs(player.getX() - this.at.x) < SETTLE_REACH && Math.abs(player.getZ() - this.at.z) < SETTLE_REACH) {
                player.teleportTo(this.at.x, this.at.y + 0.1, this.at.z);
                player.resetFallDistance();
            }
            return ++this.ticks < SETTLE_TICKS;
        }
    }
}
