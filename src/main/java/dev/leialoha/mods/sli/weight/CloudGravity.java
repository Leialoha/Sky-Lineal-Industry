package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.SliServerConfig;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.island.IslandJobs;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudGround;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudGravity {
    public static final String SINKING_TAG = SkyLinealIndustry.MOD_ID + ".sinking";
    private static final int CHECKS_PER_TICK = 256;
    private static final int SCANS_PER_TICK = 16384;
    private static final int MAX_COLUMN = 384;

    private static final Map<ServerLevel, LinkedHashSet<BlockPos>> PENDING = new IdentityHashMap<>();

    private CloudGravity() {
    }

    public static boolean isSinking(Entity entity) {
        return entity instanceof FallingBlockEntity && entity.entityTags().contains(SINKING_TAG);
    }

    public static void queue(ServerLevel level, BlockPos pos) {
        if (pos.getY() + 1 >= SliServerConfig.skyHeight()) {
            PENDING.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(pos.immutable());
        }
    }

    public static void queueAll(ServerLevel level, Collection<BlockPos> positions) {
        for (BlockPos pos : positions) {
            queue(level, pos);
        }
    }

    @SubscribeEvent
    static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            queueSolid(level, event.getPos());
            queueSolid(level, event.getPos().above());
        }
    }

    private static void queueSolid(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) {
            queue(level, pos);
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        int budget = CHECKS_PER_TICK;
        int scans = SCANS_PER_TICK;
        Iterator<Map.Entry<ServerLevel, LinkedHashSet<BlockPos>>> levels = PENDING.entrySet().iterator();
        List<Map.Entry<ServerLevel, BlockPos>> batch = new ArrayList<>();
        while (levels.hasNext() && budget > 0 && scans > 0) {
            Map.Entry<ServerLevel, LinkedHashSet<BlockPos>> entry = levels.next();
            ServerLevel level = entry.getKey();
            Iterator<BlockPos> positions = entry.getValue().iterator();
            while (positions.hasNext() && budget > 0 && scans > 0) {
                BlockPos pos = positions.next();
                positions.remove();
                scans--;
                if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
                    continue;
                }
                batch.add(Map.entry(level, pos));
                budget--;
            }
            if (entry.getValue().isEmpty()) {
                levels.remove();
            }
        }
        for (Map.Entry<ServerLevel, BlockPos> check : batch) {
            check(check.getKey(), check.getValue());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    public static void check(ServerLevel level, BlockPos pos) {
        if (pos.getY() < SliServerConfig.skyHeight() || !level.isLoaded(pos) || IslandJobs.holds(level, pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!isSubject(level, pos, state) || !CloudGround.nearCloud(level, pos)) {
            return;
        }
        if (CloudGround.supports(level, pos)) {
            if (CloudWeights.weight(state) > blockLimit(level, pos)) {
                fall(level, pos, state, true);
            } else {
                checkColumn(level, pos);
            }
            return;
        }
        if (FallingBlock.isFree(level.getBlockState(pos.below()))) {
            if (!(state.getBlock() instanceof FallingBlock)) {
                fall(level, pos, state, false);
            }
            return;
        }
        BlockPos base = pos;
        for (int i = 0; i < MAX_COLUMN && !level.getBlockState(base.below()).isAir(); i++) {
            base = base.below();
        }
        if (CloudGround.supports(level, base)) {
            checkColumn(level, base);
        }
    }

    public static int blockLimit(ServerLevel level, BlockPos pos) {
        return SliServerConfig.blockLimit() + CloudCondensers.DENSITY_LIMIT_STEP * CloudGround.density(level, pos);
    }

    public static int columnLoad(ServerLevel level, BlockPos pos) {
        return SliServerConfig.columnLoad() + CloudCondensers.DENSITY_LOAD_STEP * CloudGround.density(level, pos);
    }

    private static boolean isSubject(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
                && !isFixed(state)
                && !state.is(Blocks.SCAFFOLDING)
                && !(state.getBlock() instanceof SkyHookBlock)
                && !state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean isFixed(BlockState state) {
        return state.getBlock().defaultDestroyTime() < 0.0F;
    }

    private static void checkColumn(ServerLevel level, BlockPos base) {
        List<BlockPos> column = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = base.mutable();
        for (int i = 0; i < MAX_COLUMN && level.isInsideBuildHeight(cursor); i++) {
            BlockState state = level.getBlockState(cursor);
            if (state.isAir()) {
                break;
            }
            if (IslandJobs.holds(level, cursor)) {
                return;
            }
            weights.add(CloudWeights.weight(state));
            if (isFixed(state)) {
                break;
            }
            column.add(cursor.immutable());
            cursor.move(0, 1, 0);
        }
        int sinking = Math.min(CloudLoad.sinkCount(weights, columnLoad(level, base)), column.size());
        if (sinking == 0) {
            return;
        }
        for (int i = 0; i < sinking; i++) {
            BlockPos pos = column.get(i);
            FallingBlockEntity falling = fall(level, pos, level.getBlockState(pos), true);
            falling.setPos(falling.getX(), pos.getY() - sinking, falling.getZ());
        }
        for (int i = sinking; i < column.size(); i++) {
            shift(level, column.get(i), column.get(i - sinking));
        }
    }

    private static void shift(ServerLevel level, BlockPos from, BlockPos to) {
        BlockState state = level.getBlockState(from);
        BlockEntity blockEntity = level.getBlockEntity(from);
        CompoundTag data = blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());
        Islands.removeQuietly(level, from);
        Islands.restoreOne(level, new SavedIsland.Entry(BlockPos.ZERO, state, data), to);
    }

    private static FallingBlockEntity fall(ServerLevel level, BlockPos pos, BlockState state, boolean sinking) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        CompoundTag data = blockEntity == null ? null : blockEntity.saveWithoutMetadata(level.registryAccess());
        if (blockEntity != null) {
            level.removeBlockEntity(pos);
        }
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
        falling.blockData = data;
        if (sinking) {
            falling.addTag(SINKING_TAG);
        }
        return falling;
    }
}
