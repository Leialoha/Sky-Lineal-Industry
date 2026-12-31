package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.access.CloudGuard;
import dev.leialoha.mods.sli.access.CloudGuests;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.condenser.CloudGrowth;
import dev.leialoha.mods.sli.sky.CloudHomes;
import dev.leialoha.mods.sli.weight.CloudGravity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

public final class CloudPlatformEntity extends Entity implements IEntityWithComplexSpawn {
    private static final double ANCHOR_EPSILON = 1.0E-4;
    public static final int FORMING_TICKS = 20;
    public static final int PART_POOL = 96;
    private static final int CLAIM_REFRESH_TICKS = 40;
    private static final int CELL_BLOCKS = (int) CloudLayout.CELL_SIZE;
    private static final int ORPHAN_CHECK_TICKS = 100;
    private static final int FADE_TICKS = 1200;
    private static final int FADE_CHECK_TICKS = 20;
    private static final int LOAD_GRACE_TICKS = 40;
    public static final int OUTAGE_TICKS = 20 * 60;
    public static final int RETURN_TICKS = 20 * 60 * 5;
    private static final int REFUSED_TICKS = 20 * 10;
    private static final int WIND_CHECK_TICKS = 20;
    private static final int GUARD_CHECK_TICKS = 20;
    private static final int BLINK_TICKS = 5;
    private static final int SOFT_LANDING_TICKS = 20 * 30;
    private static final double SOFT_LANDING_HEIGHT = 64.0;
    private static final EntityDataAccessor<Long> FORMED_AT =
            SynchedEntityData.defineId(CloudPlatformEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> FADING =
            SynchedEntityData.defineId(CloudPlatformEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CloudClaims> CLAIMS =
            SynchedEntityData.defineId(CloudPlatformEntity.class, CloudClaims.SERIALIZER);
    private static final EntityDataAccessor<CloudGuard> GUARD =
            SynchedEntityData.defineId(CloudPlatformEntity.class, CloudGuard.SERIALIZER);

    private final CloudCellPart[] parts = new CloudCellPart[PART_POOL];
    private CloudLayout root = new CloudLayout(List.of());
    private CloudLayout effective = this.root;
    private Set<CloudLayout.Cell> cellSet = Set.of();
    private Map<CloudLayout.Cell, Integer> density = Map.of();
    private List<Rect> rects = List.of();
    private @Nullable UUID owner;
    private @Nullable UUID familyOwner;
    private boolean claimsDirty = true;
    private int grown;
    private int familyDensity;
    private @Nullable UUID parent;
    private int islandIndex = -1;
    private @Nullable BlockPos parentAnchor;
    private int fadeTicks = -1;
    private Set<CloudLayout.Cell> fadeCells = Set.of();
    private int loadGrace;
    private int windlessTicks = OUTAGE_TICKS;
    private boolean warned;
    private boolean toldRefused;
    private @Nullable ServerBossEvent countdown;

    public CloudPlatformEntity(EntityType<? extends CloudPlatformEntity> type, Level level) {
        super(type, level);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i] = new CloudCellPart(this);
        }
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(@Nullable UUID owner, CloudLayout layout) {
        this.owner = owner;
        this.root = layout;
        this.claimsDirty = true;
        this.applyClaims(this.entityData.get(CLAIMS));
        this.refreshGuard();
    }

    public Optional<UUID> owner() {
        return Optional.ofNullable(this.owner);
    }

    public CloudGuard guard() {
        return this.entityData.get(GUARD);
    }

    public void refreshGuard() {
        if (this.level() instanceof ServerLevel level) {
            UUID keeper = this.owner != null ? this.owner : this.familyOwner;
            this.entityData.set(GUARD, keeper == null ? CloudGuard.OPEN : CloudGuests.get(level.getServer()).guard(keeper));
        }
    }

    private void joinFamily(CloudPlatformEntity main) {
        UUID keeper = main.owner != null ? main.owner : main.familyOwner;
        if (!Objects.equals(keeper, this.familyOwner)) {
            this.familyOwner = keeper;
            this.refreshGuard();
        }
    }

    public boolean owns(BlockPos pos) {
        BlockPos anchor = this.anchor();
        int dy = pos.getY() - anchor.getY();
        if (dy < -CloudAccess.BELOW || dy > CloudAccess.ABOVE) {
            return false;
        }
        int dx = pos.getX() - anchor.getX();
        int dz = pos.getZ() - anchor.getZ();
        for (Rect rect : this.rects) {
            if (dx >= rect.x() * CELL_BLOCKS - CloudAccess.MARGIN && dx < (rect.x() + rect.width()) * CELL_BLOCKS + CloudAccess.MARGIN
                    && dz >= rect.z() * CELL_BLOCKS - CloudAccess.MARGIN && dz < (rect.z() + rect.depth()) * CELL_BLOCKS + CloudAccess.MARGIN) {
                return true;
            }
        }
        return false;
    }

    public CloudLayout layout() {
        return this.effective;
    }

    public CloudLayout rootLayout() {
        return this.root;
    }

    public CloudClaims claims() {
        return this.entityData.get(CLAIMS);
    }

    public int densityAt(CloudLayout.Cell cell) {
        return this.density.getOrDefault(cell, 0);
    }

    public CloudLayout.Cell cellAt(int blockX, int blockZ) {
        BlockPos anchor = this.anchor();
        return new CloudLayout.Cell(Math.floorDiv(blockX - anchor.getX(), CELL_BLOCKS), Math.floorDiv(blockZ - anchor.getZ(), CELL_BLOCKS));
    }

    public int densityAtBlock(int relativeX, int relativeZ) {
        return this.densityAt(new CloudLayout.Cell(Math.floorDiv(relativeX, CELL_BLOCKS), Math.floorDiv(relativeZ, CELL_BLOCKS)));
    }

    public boolean covers(CloudLayout.Cell cell) {
        return this.cellSet.contains(cell);
    }

    public double surfaceY() {
        return this.getY() + CloudLayout.THICKNESS;
    }

    public BlockPos anchor() {
        return new BlockPos(
                Mth.floor(this.getX() + ANCHOR_EPSILON),
                Mth.floor(this.surfaceY() + ANCHOR_EPSILON),
                Mth.floor(this.getZ() + ANCHOR_EPSILON));
    }

    public int grown() {
        return this.grown;
    }

    public int familyDensity() {
        return this.familyDensity;
    }

    public boolean isIsland() {
        return this.parent != null;
    }

    public int islandIndex() {
        return this.islandIndex;
    }

    public Optional<UUID> parent() {
        return Optional.ofNullable(this.parent);
    }

    public void linkIsland(CloudPlatformEntity main, int index) {
        this.parent = main.getUUID();
        this.islandIndex = index;
        this.parentAnchor = main.anchor();
        this.claimsDirty = true;
        this.joinFamily(main);
    }

    public List<CloudPlatformEntity> islands() {
        double reach = CloudGrowth.ISLAND_MAX_DISTANCE + CloudGrowth.ISLAND_REACH + CloudLayout.CELL_SIZE * 2;
        AABB around = new AABB(this.anchor()).inflate(reach, CloudGrowth.ISLAND_MAX_RISE + 4, reach);
        UUID self = this.getUUID();
        return this.level().getEntitiesOfClass(CloudPlatformEntity.class, around, platform -> self.equals(platform.parent) && !platform.isRemoved() && !platform.fading());
    }

    private @Nullable CloudPlatformEntity mainCloud(ServerLevel level) {
        return this.parent != null && level.getEntity(this.parent) instanceof CloudPlatformEntity main && !main.isRemoved() ? main : null;
    }

    public Optional<CloudPlatformEntity> main() {
        return this.isIsland() ? Optional.ofNullable(this.level() instanceof ServerLevel level ? this.mainCloud(level) : null) : Optional.of(this);
    }

    public void vanish() {
        if (!(this.level() instanceof ServerLevel level)) {
            this.discard();
            return;
        }
        if (this.fadeTicks >= 0) {
            return;
        }
        this.fadeCells = this.cellSet;
        this.fadeTicks = FADE_TICKS;
        this.entityData.set(FADING, true);
        this.entityData.set(CLAIMS, CloudClaims.EMPTY);
        this.applyClaims(CloudClaims.EMPTY);
        BlockPos anchor = this.anchor();
        for (CloudLayout.Cell cell : this.fadeCells) {
            this.queueColumns(level, anchor, cell);
        }
    }

    private boolean fadeSettled(ServerLevel level) {
        BlockPos anchor = this.anchor();
        boolean settled = true;
        for (CloudLayout.Cell cell : this.fadeCells) {
            for (int dx = 0; dx < CELL_BLOCKS; dx++) {
                for (int dz = 0; dz < CELL_BLOCKS; dz++) {
                    BlockPos pos = new BlockPos(anchor.getX() + cell.x() * CELL_BLOCKS + dx, anchor.getY(), anchor.getZ() + cell.z() * CELL_BLOCKS + dz);
                    if (level.isLoaded(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                        CloudGravity.queue(level, pos);
                        settled = false;
                    }
                }
            }
        }
        return settled;
    }

    public boolean fading() {
        return this.entityData.get(FADING);
    }

    private void queueColumns(ServerLevel level, BlockPos anchor, CloudLayout.Cell cell) {
        for (int dx = 0; dx < CELL_BLOCKS; dx++) {
            for (int dz = 0; dz < CELL_BLOCKS; dz++) {
                CloudGravity.queueColumn(level, new BlockPos(anchor.getX() + cell.x() * CELL_BLOCKS + dx, anchor.getY(), anchor.getZ() + cell.z() * CELL_BLOCKS + dz));
            }
        }
    }

    public void syncIslands() {
        if (!(this.level() instanceof ServerLevel level) || this.isIsland()) {
            return;
        }
        List<CloudPlatformEntity> existing = this.islands();
        BlockPos anchor = this.anchor();
        for (CloudGrowth.Island island : CloudCondensers.islands(this)) {
            int count = CloudCondensers.islandCount(this, island.index(), this.grown);
            CloudPlatformEntity found = null;
            for (CloudPlatformEntity platform : existing) {
                if (platform.islandIndex == island.index()) {
                    if (found == null) {
                        found = platform;
                    } else {
                        platform.discard();
                    }
                }
            }
            if (found != null) {
                found.markClaimsDirty();
            } else if (count > 0) {
                BlockPos at = anchor.offset(island.offset());
                if (level.areEntitiesLoaded(ChunkPos.pack(at))) {
                    CloudPlatforms.spawnIsland(level, this, island.index(), at);
                }
            }
        }
    }

    public void restoreGrowth(int grown) {
        this.grown = Math.max(0, grown);
        this.claimsDirty = true;
    }

    public void restoreDensity(int density) {
        this.familyDensity = Math.max(0, density);
        this.claimsDirty = true;
    }

    public void allowWithoutWind(int ticks) {
        this.windlessTicks = ticks;
        this.warned = false;
    }

    public int windlessTicks() {
        return this.windlessTicks;
    }

    private void watchWind(ServerLevel level) {
        if (this.owner == null || this.tickCount % WIND_CHECK_TICKS != 0 || !this.settled(level)) {
            return;
        }
        CloudCondensers.Power power = CloudCondensers.power(this);
        if (this.grown <= power.poweredBudget() && this.familyDensity <= power.poweredDensity()) {
            if (this.warned) {
                this.tellOwner(level, Component.translatable("sli.cloud.wind_back"));
            }
            this.warned = false;
            this.toldRefused = false;
            this.windlessTicks = OUTAGE_TICKS;
            this.hideCountdown();
            return;
        }
        if (power.unknown()) {
            return;
        }
        if (!this.warned) {
            this.warned = true;
            this.tellOwner(level, Component.translatable("sli.cloud.no_wind", clock(this.windlessTicks)));
        }
        if (this.toldRefused) {
            this.hideCountdown();
        } else {
            this.showCountdown(level);
        }
        this.windlessTicks -= WIND_CHECK_TICKS;
        if (this.windlessTicks < 0) {
            this.packAway(level);
        }
    }

    private void showCountdown(ServerLevel level) {
        if (this.countdown == null) {
            this.countdown = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        }
        ServerBossEvent bar = this.countdown;
        bar.setName(Component.translatable("sli.cloud.countdown", clock(this.windlessTicks)));
        bar.setProgress(Math.clamp((float) this.windlessTicks / (this.windlessTicks > OUTAGE_TICKS ? RETURN_TICKS : OUTAGE_TICKS), 0.0F, 1.0F));
        List<AABB> above = this.landingAreas();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.getUUID().equals(this.owner) || player.level() == level && above.stream().anyMatch(area -> area.contains(player.position()))) {
                bar.addPlayer(player);
            } else {
                bar.removePlayer(player);
            }
        }
    }

    public boolean blinking() {
        return this.countdown != null && this.tickCount % WIND_CHECK_TICKS < BLINK_TICKS;
    }

    private void hideCountdown() {
        if (this.countdown != null) {
            this.countdown.removeAllPlayers();
            this.countdown = null;
        }
    }

    public int countdownSeconds() {
        return this.countdown == null ? 0 : Math.max(0, this.windlessTicks) / 20;
    }

    public boolean showsCountdownTo(ServerPlayer player) {
        return this.countdown != null && this.countdown.getPlayers().contains(player);
    }

    public List<AABB> landingAreas() {
        List<AABB> above = new ArrayList<>();
        above.add(this.landingArea());
        this.islands().forEach(island -> above.add(island.landingArea()));
        return above;
    }

    private void packAway(ServerLevel level) {
        List<AABB> above = this.landingAreas();
        CloudPlatforms.Outcome outcome = CloudPlatforms.dissolve(this, SliServerConfig.skyHeight(), () -> {
            for (ServerPlayer player : level.players()) {
                if (above.stream().anyMatch(area -> area.contains(player.position()))) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING_TICKS, 0, false, false, true));
                }
            }
            this.tellOwner(level, Component.translatable("sli.cloud.packed_away"));
        });
        this.hideCountdown();
        if (!outcome.succeeded()) {
            this.windlessTicks = REFUSED_TICKS;
            if (!this.toldRefused) {
                this.toldRefused = true;
                this.tellOwner(level, Component.translatable("sli.cloud.cannot_pack", outcome.refusal()));
            }
        }
    }

    private AABB landingArea() {
        return this.layoutBounds().inflate(CloudLayout.CELL_SIZE, 1.0, CloudLayout.CELL_SIZE).expandTowards(0.0, SOFT_LANDING_HEIGHT, 0.0);
    }

    private void tellOwner(ServerLevel level, Component message) {
        ServerPlayer player = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
        if (player != null) {
            player.sendSystemMessage(message);
        }
    }

    private static String clock(int ticks) {
        int seconds = Math.max(0, ticks) / 20;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    public boolean loading() {
        return this.loadGrace > 0;
    }

    private boolean settled(ServerLevel level) {
        if (this.loading() || this.owner != null && IslandJobs.busy(this.owner)) {
            return false;
        }
        AABB bounds = this.layoutBounds();
        return level.hasChunksAt(Mth.floor(bounds.minX), Mth.floor(bounds.minZ), Mth.floor(bounds.maxX), Mth.floor(bounds.maxZ));
    }

    private void grow(ServerLevel level) {
        if (this.isIsland() || !this.claimsDirty && this.tickCount % CloudCondensers.GROWTH_TICKS != 0 || !this.settled(level)) {
            return;
        }
        CloudCondensers.Power power = CloudCondensers.power(this);
        int most = CloudCondensers.maxGrowth(this);
        int limit = Math.min(power.budget(), most);
        if (this.grown > limit) {
            this.grown = limit;
            this.claimsDirty = true;
        } else if (this.grown < Math.min(power.poweredBudget(), most) && this.tickCount % CloudCondensers.GROWTH_TICKS == 0) {
            this.grown++;
            this.claimsDirty = true;
        }
    }

    public void markClaimsDirty() {
        this.claimsDirty = true;
    }

    public void refreshClaims() {
        this.claimsDirty = false;
        if (!(this.level() instanceof ServerLevel level) || this.fadeTicks >= 0) {
            return;
        }
        CloudClaims next;
        if (this.isIsland()) {
            CloudPlatformEntity main = this.mainCloud(level);
            if (main == null) {
                return;
            }
            this.joinFamily(main);
            int count = CloudCondensers.islandCount(main, this.islandIndex, main.grown);
            if (count <= 0) {
                this.vanish();
                return;
            }
            List<CloudLayout.Cell> cells = CloudCondensers.islands(main).get(this.islandIndex).cells();
            next = CloudCondensers.claims(this.root, cells, count, main.familyDensity);
        } else if (this.settled(level)) {
            CloudCondensers.Power power = CloudCondensers.power(this);
            this.grown = Math.min(this.grown, power.budget());
            this.familyDensity = power.heldDensity(this.familyDensity);
            next = CloudCondensers.claims(this, this.grown, this.familyDensity);
        } else {
            next = CloudCondensers.claims(this, this.grown, this.familyDensity);
        }
        if (!this.isIsland() && !this.loading()) {
            this.syncIslands();
        }
        if (next.equals(this.entityData.get(CLAIMS))) {
            return;
        }
        Set<CloudLayout.Cell> before = this.cellSet;
        Map<CloudLayout.Cell, Integer> densityBefore = this.density;
        this.entityData.set(CLAIMS, next);
        this.applyClaims(next);
        BlockPos anchor = this.anchor();
        for (CloudLayout.Cell cell : before) {
            if (!this.cellSet.contains(cell) || this.densityAt(cell) < densityBefore.getOrDefault(cell, 0)) {
                this.queueColumns(level, anchor, cell);
            }
        }
    }

    private void applyClaims(CloudClaims claims) {
        Set<CloudLayout.Cell> cells = new LinkedHashSet<>();
        if (this.entityData.get(FADING)) {
            claims = CloudClaims.EMPTY;
        } else {
            cells.addAll(this.root.cells());
        }
        Map<CloudLayout.Cell, Integer> density = new HashMap<>();
        for (CloudClaims.Claim claim : claims.claims()) {
            if (cells.size() >= CloudLayout.MAX_TOTAL_CELLS && !cells.contains(claim.cell())) {
                continue;
            }
            cells.add(claim.cell());
            if (claim.density() > 0) {
                density.put(claim.cell(), claim.density());
            }
        }
        this.effective = new CloudLayout(new ArrayList<>(cells));
        this.cellSet = Set.copyOf(cells);
        this.density = Map.copyOf(density);
        this.rects = Rect.cover(cells);
        this.placeParts();
    }

    private void placeParts() {
        for (int i = 0; i < this.parts.length; i++) {
            if (i < this.rects.size()) {
                Rect rect = this.rects.get(i);
                double width = rect.width() * CloudLayout.CELL_SIZE;
                double depth = rect.depth() * CloudLayout.CELL_SIZE;
                this.parts[i].place(this.getX() + rect.x() * CloudLayout.CELL_SIZE + width / 2.0, this.getY(),
                        this.getZ() + rect.z() * CloudLayout.CELL_SIZE + depth / 2.0, width, depth, true);
            } else {
                this.parts[i].place(this.getX(), this.getY(), this.getZ(), CloudLayout.CELL_SIZE, CloudLayout.CELL_SIZE, false);
            }
        }
    }

    @Override
    public void setPos(double x, double y, double z) {
        super.setPos(x, y, z);
        if (this.parts != null) {
            this.placeParts();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount % GUARD_CHECK_TICKS == 0) {
            this.refreshGuard();
        }
        if (this.level() instanceof ServerLevel level) {
            if (this.loadGrace > 0 && --this.loadGrace == 0) {
                this.claimsDirty = true;
            }
            if (this.fadeTicks >= 0) {
                if (this.fadeTicks-- == 0 || this.tickCount % FADE_CHECK_TICKS == 0 && this.fadeSettled(level)) {
                    this.discard();
                }
                return;
            }
            if (this.isIsland() && !this.loading() && this.tickCount % ORPHAN_CHECK_TICKS == 0 && this.parentAnchor != null
                    && level.areEntitiesLoaded(ChunkPos.pack(this.parentAnchor)) && this.mainCloud(level) == null) {
                this.vanish();
                return;
            }
            if (this.owner != null && this.tickCount % GUARD_CHECK_TICKS == 0) {
                CloudHomes.get(level.getServer()).recordIfUnknown(this.owner, CloudHomes.Home.of(this));
            }
            this.grow(level);
            if (this.claimsDirty || this.tickCount % CLAIM_REFRESH_TICKS == 0) {
                this.refreshClaims();
            }
            this.watchWind(level);
            if (this.countdown != null) {
                this.countdown.setColor(this.blinking() ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.RED);
            }
        }
        this.placeParts();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.hideCountdown();
        if (reason.shouldDestroy() && this.owner != null && this.level() instanceof ServerLevel level) {
            CloudHomes.get(level.getServer()).forget(this.owner, CloudHomes.Home.of(this));
        }
        if (reason.shouldDestroy() && !this.isIsland() && this.fadeTicks < 0 && this.level() instanceof ServerLevel) {
            this.islands().forEach(CloudPlatformEntity::vanish);
        }
        super.remove(reason);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if ((CLAIMS.equals(accessor) || FADING.equals(accessor)) && this.parts != null && this.level().isClientSide()) {
            this.applyClaims(this.entityData.get(CLAIMS));
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.parts;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(packet.getId() + i + 1);
        }
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        CloudLayout.STREAM_CODEC.encode(buffer, this.root);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        this.root = CloudLayout.STREAM_CODEC.decode(buffer);
        this.applyClaims(this.entityData.get(CLAIMS));
    }

    public AABB layoutBounds() {
        double radius = this.effective.radius();
        return new AABB(this.getX() - radius, this.getY(), this.getZ() - radius, this.getX() + radius, this.surfaceY(), this.getZ() + radius);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = Math.max(64.0, this.effective.radius() * 4.0) * getViewScale();
        return distance < range * range;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    public void startForming() {
        this.entityData.set(FORMED_AT, this.level().getGameTime());
    }

    public float formation(float partialTicks) {
        long formedAt = this.entityData.get(FORMED_AT);
        if (formedAt == Long.MIN_VALUE) {
            return 0.0F;
        }
        float age = this.level().getGameTime() - formedAt + partialTicks;
        return Math.clamp(1.0F - age / FORMING_TICKS, 0.0F, 1.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(FORMED_AT, Long.MIN_VALUE);
        entityData.define(CLAIMS, CloudClaims.EMPTY);
        entityData.define(FADING, false);
        entityData.define(GUARD, CloudGuard.OPEN);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.root = input.read("layout", CloudLayout.CODEC).orElseGet(() -> new CloudLayout(List.of()));
        this.grown = input.getIntOr("grown", 0);
        this.familyDensity = input.getIntOr("family_density", 0);
        this.parent = input.read("parent", UUIDUtil.CODEC).orElse(null);
        this.familyOwner = input.read("family_owner", UUIDUtil.CODEC).orElse(null);
        this.islandIndex = input.getIntOr("island", -1);
        this.parentAnchor = input.read("parent_anchor", BlockPos.CODEC).orElse(null);
        this.windlessTicks = input.getIntOr("windless_ticks", RETURN_TICKS);
        this.loadGrace = LOAD_GRACE_TICKS;
        this.claimsDirty = true;
        this.applyClaims(this.entityData.get(CLAIMS));
        this.refreshGuard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
        output.store("layout", CloudLayout.CODEC, this.root);
        output.putInt("grown", this.grown);
        output.putInt("family_density", this.familyDensity);
        output.putInt("windless_ticks", this.windlessTicks);
        output.storeNullable("parent", UUIDUtil.CODEC, this.parent);
        output.storeNullable("family_owner", UUIDUtil.CODEC, this.familyOwner);
        output.putInt("island", this.islandIndex);
        output.storeNullable("parent_anchor", BlockPos.CODEC, this.parentAnchor);
    }

    record Rect(int x, int z, int width, int depth) {
        static List<Rect> cover(Set<CloudLayout.Cell> cells) {
            List<CloudLayout.Cell> sorted = new ArrayList<>(cells);
            sorted.sort((a, b) -> a.z() != b.z() ? Integer.compare(a.z(), b.z()) : Integer.compare(a.x(), b.x()));
            Set<CloudLayout.Cell> used = new HashSet<>();
            List<Rect> rects = new ArrayList<>();
            for (CloudLayout.Cell start : sorted) {
                if (used.contains(start)) {
                    continue;
                }
                int width = 1;
                while (free(cells, used, start.x() + width, start.z())) {
                    width++;
                }
                int depth = 1;
                while (rowFree(cells, used, start.x(), start.z() + depth, width)) {
                    depth++;
                }
                for (int dz = 0; dz < depth; dz++) {
                    for (int dx = 0; dx < width; dx++) {
                        used.add(new CloudLayout.Cell(start.x() + dx, start.z() + dz));
                    }
                }
                rects.add(new Rect(start.x(), start.z(), width, depth));
            }
            return List.copyOf(rects);
        }

        private static boolean free(Set<CloudLayout.Cell> cells, Set<CloudLayout.Cell> used, int x, int z) {
            CloudLayout.Cell cell = new CloudLayout.Cell(x, z);
            return cells.contains(cell) && !used.contains(cell);
        }

        private static boolean rowFree(Set<CloudLayout.Cell> cells, Set<CloudLayout.Cell> used, int x, int z, int width) {
            for (int dx = 0; dx < width; dx++) {
                if (!free(cells, used, x + dx, z)) {
                    return false;
                }
            }
            return true;
        }
    }
}
