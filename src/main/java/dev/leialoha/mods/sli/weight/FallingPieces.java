package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class FallingPieces {
    private static final String KEY = SkyLinealIndustry.MOD_ID + ".piece";
    private static final double GRAVITY = 0.04;
    private static final double DRAG = 0.98;
    private static final double EPSILON = 1.0E-4;
    private static final int GATHER_TICKS = 40;
    private static final int VOID_MARGIN = 64;

    private static final Map<ServerLevel, Map<String, List<Member>>> TICKED = new IdentityHashMap<>();
    private static final Map<String, Integer> GATHERING = new HashMap<>();
    private static final Map<String, Set<UUID>> HIT = new HashMap<>();
    private static final Predicate<Entity> HITTABLE = EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(EntitySelector.LIVING_ENTITY_STILL_ALIVE);

    private FallingPieces() {
    }

    private record Member(FallingBlockEntity entity, BlockPos offset, int size, int start) {
        double base() {
            return this.entity.getY() - this.offset.getY();
        }
    }

    public static boolean isMember(FallingBlockEntity entity) {
        return entity.getPersistentData().contains(KEY);
    }

    public static void launch(ServerLevel level, List<BlockPos> positions) {
        List<SavedIsland.Entry> entries = new ArrayList<>(positions.size());
        BlockPos origin = positions.getFirst();
        for (BlockPos pos : positions) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            CompoundTag data = blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());
            entries.add(new SavedIsland.Entry(pos.subtract(origin), level.getBlockState(pos), data));
        }
        for (BlockPos pos : positions) {
            Islands.removeQuietly(level, pos);
        }
        String id = UUID.randomUUID().toString();
        for (int i = 0; i < entries.size(); i++) {
            SavedIsland.Entry entry = entries.get(i);
            FallingBlockEntity falling = FallingBlockEntity.fall(level, positions.get(i), entry.state());
            falling.blockData = entry.blockEntity();
            assign(falling, id, entry.offset(), entries.size(), positions.get(i).getY());
        }
        for (int i = 0; i < entries.size(); i++) {
            BlockPos pos = positions.get(i);
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, entries.get(i).state().getBlock());
        }
    }

    private static void assign(FallingBlockEntity entity, String id, BlockPos offset, int size, int start) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("x", offset.getX());
        tag.putInt("y", offset.getY());
        tag.putInt("z", offset.getZ());
        tag.putInt("size", size);
        tag.putInt("start", start);
        entity.getPersistentData().put(KEY, tag);
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof FallingBlockEntity falling && falling.level() instanceof ServerLevel level && isMember(falling)) {
            event.setCanceled(true);
            falling.commonTick();
            falling.time++;
            CompoundTag tag = falling.getPersistentData().getCompoundOrEmpty(KEY);
            BlockPos offset = new BlockPos(tag.getIntOr("x", 0), tag.getIntOr("y", 0), tag.getIntOr("z", 0));
            TICKED.computeIfAbsent(level, key -> new LinkedHashMap<>())
                    .computeIfAbsent(tag.getStringOr("id", ""), key -> new ArrayList<>())
                    .add(new Member(falling, offset, tag.getIntOr("size", 1), tag.getIntOr("start", falling.getBlockY())));
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Map<String, List<Member>> pieces = TICKED.remove(level);
        if (pieces != null) {
            pieces.forEach((id, members) -> {
                members.removeIf(member -> member.entity().isRemoved());
                if (!members.isEmpty()) {
                    tick(level, id, members);
                }
            });
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TICKED.clear();
        GATHERING.clear();
        HIT.clear();
    }

    private static void tick(ServerLevel level, String id, List<Member> members) {
        if (members.size() < members.getFirst().size() && GATHERING.merge(id, 1, Integer::sum) <= GATHER_TICKS) {
            for (Member member : members) {
                member.entity().setDeltaMovement(Vec3.ZERO);
            }
            return;
        }
        GATHERING.remove(id);
        Map<Long, List<Member>> heights = new LinkedHashMap<>();
        for (Member member : members) {
            heights.computeIfAbsent(Math.round(member.base() / EPSILON), key -> new ArrayList<>()).add(member);
        }
        boolean split = heights.size() > 1 || members.size() != members.getFirst().size();
        Set<UUID> hit = HIT.remove(id);
        for (List<Member> piece : heights.values()) {
            String part = split ? UUID.randomUUID().toString() : id;
            if (hit != null) {
                HIT.put(part, new HashSet<>(hit));
            }
            if (split) {
                for (Member member : piece) {
                    assign(member.entity(), part, member.offset(), piece.size(), member.start());
                }
            }
            advance(level, part, piece);
        }
    }

    private static void advance(ServerLevel level, String id, List<Member> piece) {
        double base = piece.getFirst().base();
        double speed = piece.getFirst().entity().getDeltaMovement().y - GRAVITY;
        double target = base + speed;
        List<Member> undersides = undersides(piece);
        List<CloudPlatformEntity> clouds = cloudsAround(level, piece, speed);
        for (int height = Mth.floor(base + EPSILON); height >= target; height--) {
            for (Member member : undersides) {
                if (rests(level, clouds, at(member, height))) {
                    strike(level, id, piece, height);
                    HIT.remove(id);
                    settle(level, piece, height);
                    return;
                }
            }
        }
        strike(level, id, piece, target);
        boolean lost = true;
        for (Member member : piece) {
            FallingBlockEntity entity = member.entity();
            entity.setPos(entity.getX(), target + member.offset().getY(), entity.getZ());
            entity.setDeltaMovement(0.0, speed * DRAG, 0.0);
            lost &= entity.getY() < level.getMinY() - VOID_MARGIN;
        }
        if (lost) {
            HIT.remove(id);
            piece.forEach(member -> member.entity().discard());
        }
    }

    private static void strike(ServerLevel level, String id, List<Member> piece, double base) {
        if (!SliServerConfig.debrisDamage()) {
            return;
        }
        double moved = base - piece.getFirst().base();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, bounds(piece).expandTowards(0.0, moved, 0.0), HITTABLE)) {
            if (HIT.getOrDefault(id, Set.of()).contains(entity.getUUID())) {
                continue;
            }
            int damage = 0;
            Member striker = null;
            for (Member member : piece) {
                if (member.entity().getBoundingBox().expandTowards(0.0, moved, 0.0).intersects(entity.getBoundingBox())) {
                    int dealt = Debris.damage(member.start() - base - member.offset().getY(), CloudWeights.weight(member.entity().getBlockState()));
                    if (dealt > damage) {
                        damage = dealt;
                        striker = member;
                    }
                }
            }
            if (striker != null) {
                HIT.computeIfAbsent(id, key -> new HashSet<>()).add(entity.getUUID());
                entity.hurtServer(level, level.damageSources().fallingBlock(striker.entity()), damage);
            }
        }
    }

    private static AABB bounds(List<Member> piece) {
        AABB area = piece.getFirst().entity().getBoundingBox();
        for (Member member : piece) {
            area = area.minmax(member.entity().getBoundingBox());
        }
        return area;
    }

    private static List<Member> undersides(List<Member> piece) {
        Set<BlockPos> offsets = new HashSet<>();
        for (Member member : piece) {
            offsets.add(member.offset());
        }
        return piece.stream().filter(member -> !offsets.contains(member.offset().below())).toList();
    }

    private static List<CloudPlatformEntity> cloudsAround(ServerLevel level, List<Member> piece, double speed) {
        return level.getEntitiesOfClass(CloudPlatformEntity.class, bounds(piece).expandTowards(0.0, speed, 0.0).inflate(CloudLayout.MAX_REACH, 2.0, CloudLayout.MAX_REACH));
    }

    private static BlockPos at(Member member, int height) {
        return BlockPos.containing(member.entity().getX(), height + member.offset().getY(), member.entity().getZ());
    }

    private static boolean rests(ServerLevel level, Collection<CloudPlatformEntity> clouds, BlockPos pos) {
        BlockPos below = pos.below();
        if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            return true;
        }
        for (CloudPlatformEntity cloud : clouds) {
            if (cloud.anchor().getY() == pos.getY() && cloud.covers(cloud.cellAt(pos.getX(), pos.getZ()))) {
                return true;
            }
        }
        return false;
    }

    private static void settle(ServerLevel level, List<Member> piece, int height) {
        List<Member> upwards = new ArrayList<>(piece);
        upwards.sort(Comparator.comparingInt(member -> member.offset().getY()));
        List<BlockPos> placed = new ArrayList<>(piece.size());
        for (Member member : upwards) {
            BlockPos pos = at(member, height);
            SavedIsland.Entry entry = new SavedIsland.Entry(BlockPos.ZERO, member.entity().getBlockState(), member.entity().blockData);
            if (level.isInsideBuildHeight(pos) && level.getBlockState(pos).canBeReplaced()) {
                Islands.restoreQuietly(level, entry, pos);
                placed.add(pos);
            } else {
                Islands.dropAsItem(level, entry, pos);
            }
            member.entity().discard();
        }
        for (BlockPos pos : placed) {
            BlockState state = level.getBlockState(pos);
            Block.updateOrDestroy(state, Block.updateFromNeighbourShapes(state, level, pos), level, pos, Block.UPDATE_ALL);
        }
        for (BlockPos pos : placed) {
            BlockState state = level.getBlockState(pos);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, state.isAir() ? Blocks.AIR : state.getBlock());
            CloudGravity.queue(level, pos);
        }
    }
}
