package dev.leialoha.mods.sli.balloon;

import dev.leialoha.mods.sli.registry.SliEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoveSimulationType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BalloonEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(BalloonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(BalloonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(BalloonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(BalloonEntity.class, EntityDataSerializers.INT);
    private static final double HEIGHT = 2.9;
    private static final double STAGGER = 0.35;
    private static final double RING = 0.65;
    private static final double PULL = 0.1;
    private static final double DRAG = 0.8;
    private static final double BOB = 0.06;
    private static final double BOB_SPEED = 0.08;
    private static final double SNAP = 10.0;

    public BalloonEntity(EntityType<? extends BalloonEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    static BalloonEntity spawn(ServerPlayer owner, DyeColor color) {
        BalloonEntity balloon = new BalloonEntity(SliEntities.BALLOON.get(), owner.level());
        balloon.entityData.set(OWNER, owner.getId());
        balloon.entityData.set(COLOR, color.getId());
        balloon.setPos(owner.getEyePosition());
        owner.level().addFreshEntity(balloon);
        return balloon;
    }

    void arrange(int slot, int count) {
        this.entityData.set(SLOT, slot);
        this.entityData.set(COUNT, count);
    }

    public DyeColor color() {
        return DyeColor.byId(this.entityData.get(COLOR));
    }

    public @Nullable Player owner() {
        return this.level().getEntity(this.entityData.get(OWNER)) instanceof Player player ? player : null;
    }

    private Vec3 target(Player owner) {
        int slot = this.entityData.get(SLOT);
        int count = this.entityData.get(COUNT);
        double bob = Math.sin(this.tickCount * BOB_SPEED + slot * 1.7) * BOB;
        double x = 0.0;
        double z = 0.0;
        if (count > 1) {
            double angle = Math.PI * 2.0 * slot / count;
            x = Math.cos(angle) * RING;
            z = Math.sin(angle) * RING;
        }
        return owner.position().add(x, HEIGHT + (slot % 2) * STAGGER + bob, z);
    }

    @Override
    public void tick() {
        super.tick();
        Player owner = this.owner();
        if (owner == null || owner.isRemoved()) {
            if (!this.level().isClientSide()) {
                this.discard();
            }
            return;
        }
        Vec3 offset = this.target(owner).subtract(this.position());
        if (offset.length() > SNAP) {
            this.setPos(owner.getEyePosition());
            this.setOldPosAndRot();
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().scale(DRAG).add(offset.scale(PULL)));
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player != this.owner() || !player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Balloons.untie(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public MoveSimulationType getMoveSimulationType() {
        return MoveSimulationType.SERVER_AND_CLIENT;
    }

    @Override
    public boolean isPickable() {
        if (!this.level().isClientSide()) {
            return this.isAlive();
        }
        Player owner = this.owner();
        return owner != null && owner.isLocalPlayer() && Balloons.reachesForBalloon(owner);
    }

    @Override
    public boolean canBeHitByProjectile() {
        return this.isAlive();
    }

    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (source instanceof Player && this.owner() instanceof ServerPlayer owner) {
            Balloons.pop(owner, this);
        }
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(Balloons.item(this.color()));
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(OWNER, 0);
        entityData.define(COLOR, 0);
        entityData.define(SLOT, 0);
        entityData.define(COUNT, 1);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
