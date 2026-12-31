package dev.leialoha.mods.sli.platform;

import dev.leialoha.mods.sli.access.CloudAccess;
import dev.leialoha.mods.sli.bottle.CloudBottling;
import dev.leialoha.mods.sli.weight.CloudGravity;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

public final class CloudCellPart extends PartEntity<CloudPlatformEntity> {
    private static final double ONE_WAY_TOLERANCE = 1.0E-3;
    private static final EntityDimensions SIZE = EntityDimensions.fixed(CloudLayout.CELL_SIZE, CloudLayout.THICKNESS);

    private boolean active;
    private double width = CloudLayout.CELL_SIZE;
    private double depth = CloudLayout.CELL_SIZE;

    CloudCellPart(CloudPlatformEntity parent) {
        super(parent);
        this.refreshDimensions();
    }

    public boolean isActive() {
        return this.active;
    }

    void place(double x, double y, double z, double width, double depth, boolean active) {
        this.active = active;
        this.width = width;
        this.depth = depth;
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
        if (!this.active || other instanceof Projectile) {
            return false;
        }
        if (other instanceof FallingBlockEntity && (other.level().isClientSide() || CloudGravity.isSinking(other))) {
            return false;
        }
        return other == null || !CloudAccess.isStranger(other, this.getParent()) && other.getBoundingBox().minY >= this.getBoundingBox().maxY - ONE_WAY_TOLERANCE;
    }

    @Override
    public boolean isPickable() {
        return this.active;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        InteractionResult bottled = CloudBottling.fill(player, hand);
        if (bottled != InteractionResult.PASS) {
            return bottled;
        }
        return this.active ? CloudBuilding.place(this, player, hand, location) : InteractionResult.PASS;
    }

    //? if >=26.4 {
    /*@Override
    public Entity getGraphRoot() {
        return this.getParent().getGraphRoot();
    }
    *///?} else {
    @Override
    public boolean is(Entity other) {
        return this == other || this.getParent() == other;
    }
    //?}

    @Override
    protected AABB makeBoundingBox(Vec3 position) {
        double halfWidth = (this.width > 0.0 ? this.width : CloudLayout.CELL_SIZE) / 2.0;
        double halfDepth = (this.depth > 0.0 ? this.depth : CloudLayout.CELL_SIZE) / 2.0;
        return new AABB(position.x - halfWidth, position.y, position.z - halfDepth,
                position.x + halfWidth, position.y + CloudLayout.THICKNESS, position.z + halfDepth);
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
