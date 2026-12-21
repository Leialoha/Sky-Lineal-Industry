package dev.leialoha.mods.sli.bottle;

import dev.leialoha.mods.sli.registry.SliEntities;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BottleRocketEntity extends Entity {
    public static final int MAX_CLIMB = 80;
    private static final double START_SPEED = 0.05;
    private static final double ACCELERATION = 0.04;

    private @Nullable UUID owner;
    private double launchX;
    private double launchY;
    private double launchZ;
    private int skyHeight;

    public BottleRocketEntity(EntityType<? extends BottleRocketEntity> type, Level level) {
        super(type, level);
    }

    public static BottleRocketEntity launch(ServerLevel level, @Nullable UUID owner, Vec3 from, int skyHeight) {
        BottleRocketEntity rocket = new BottleRocketEntity(SliEntities.BOTTLE_ROCKET.get(), level);
        rocket.setPos(from);
        rocket.owner = owner;
        rocket.launchX = from.x;
        rocket.launchY = from.y;
        rocket.launchZ = from.z;
        rocket.skyHeight = skyHeight;
        rocket.setDeltaMovement(0.0, START_SPEED, 0.0);
        level.addFreshEntity(rocket);
        return rocket;
    }

    public static boolean reachesClouds(double launchY, int skyHeight) {
        return launchY >= skyHeight - MAX_CLIMB;
    }

    public Optional<UUID> owner() {
        return Optional.ofNullable(this.owner);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.level().addParticle(ParticleTypes.FIREWORK, this.getX(), this.getY() - 0.3, this.getZ(),
                    this.random.nextGaussian() * 0.05, -0.2, this.random.nextGaussian() * 0.05);
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(0.0, motion.y + ACCELERATION, 0.0);
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.horizontalCollision || this.verticalCollision) {
            this.finish(level, false);
        } else if (this.getY() - this.launchY >= MAX_CLIMB) {
            this.finish(level, reachesClouds(this.launchY, this.skyHeight));
        }
    }

    private void finish(ServerLevel level, boolean caught) {
        if (caught) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 30, 0.6, 0.3, 0.6, 0.02);
        } else {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.AMBIENT, 3.0F, 1.0F);
            level.sendParticles(ParticleTypes.FIREWORK, this.getX(), this.getY(), this.getZ(), 40, 0.2, 0.2, 0.2, 0.15);
        }
        ItemStack result = caught ? new ItemStack(SliItems.CLOUD_IN_A_BOTTLE.get()) : new ItemStack(Items.GLASS_BOTTLE);
        level.addFreshEntity(new ItemEntity(level, this.launchX, this.getY(), this.launchZ, result, 0.0, 0.0, 0.0));
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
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
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.launchX = input.getDoubleOr("launch_x", this.getX());
        this.launchY = input.getDoubleOr("launch_y", this.getY());
        this.launchZ = input.getDoubleOr("launch_z", this.getZ());
        this.skyHeight = input.getIntOr("sky_height", (int) Math.ceil(this.getY()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
        output.putDouble("launch_x", this.launchX);
        output.putDouble("launch_y", this.launchY);
        output.putDouble("launch_z", this.launchZ);
        output.putInt("sky_height", this.skyHeight);
    }
}
