package dev.leialoha.mods.sli.platform;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

public final class CloudCellPart extends PartEntity<CloudPlatformEntity> {
    private static final EntityDimensions SIZE = EntityDimensions.fixed(CloudLayout.CELL_SIZE, CloudLayout.THICKNESS);

    private boolean active;

    CloudCellPart(CloudPlatformEntity parent) {
        super(parent);
        this.refreshDimensions();
    }

    public boolean isActive() {
        return this.active;
    }

    void place(double x, double y, double z, boolean active) {
        this.active = active;
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.xOld = x;
        this.yOld = y;
        this.zOld = z;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.active && !(other instanceof Projectile);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean is(Entity other) {
        return this == other || this.getParent() == other;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return SIZE;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
