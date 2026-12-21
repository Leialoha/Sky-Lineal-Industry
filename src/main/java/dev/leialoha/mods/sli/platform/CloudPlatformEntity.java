package dev.leialoha.mods.sli.platform;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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
    private static final EntityDataAccessor<Long> FORMED_AT =
            SynchedEntityData.defineId(CloudPlatformEntity.class, EntityDataSerializers.LONG);

    private final CloudCellPart[] parts = new CloudCellPart[CloudLayout.MAX_CELLS];
    private CloudLayout layout = new CloudLayout(List.of());
    private @Nullable UUID owner;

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
        this.layout = layout;
        this.placeParts();
    }

    public Optional<UUID> owner() {
        return Optional.ofNullable(this.owner);
    }

    public CloudLayout layout() {
        return this.layout;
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

    private void placeParts() {
        List<CloudLayout.Cell> cells = this.layout.cells();
        for (int i = 0; i < this.parts.length; i++) {
            if (i < cells.size()) {
                CloudLayout.Cell cell = cells.get(i);
                this.parts[i].place(this.getX() + this.layout.centerX(cell), this.getY(), this.getZ() + this.layout.centerZ(cell), true);
            } else {
                this.parts[i].place(this.getX(), this.getY(), this.getZ(), false);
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
        this.placeParts();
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
        CloudLayout.STREAM_CODEC.encode(buffer, this.layout);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        this.layout = CloudLayout.STREAM_CODEC.decode(buffer);
        this.placeParts();
    }

    public AABB layoutBounds() {
        double radius = this.layout.radius();
        return new AABB(this.getX() - radius, this.getY(), this.getZ() - radius, this.getX() + radius, this.surfaceY(), this.getZ() + radius);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = Math.max(64.0, this.layout.radius() * 4.0) * getViewScale();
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
        return Mth.clamp(1.0F - age / FORMING_TICKS, 0.0F, 1.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(FORMED_AT, Long.MIN_VALUE);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.layout = input.read("layout", CloudLayout.CODEC).orElseGet(() -> new CloudLayout(List.of()));
        this.placeParts();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
        output.store("layout", CloudLayout.CODEC, this.layout);
    }
}
