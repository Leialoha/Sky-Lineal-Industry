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
import java.util.Comparator;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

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
            Structures.changed(level, pos);
        }
    }

    public static void queueAll(ServerLevel level, Collection<BlockPos> positions) {
        for (BlockPos pos : positions) {
            queue(level, pos);
        }
    }

    public static void queueColumn(ServerLevel level, BlockPos base) {
        queue(level, base);
        BlockPos pos = base.above();
        for (int i = 1; i < MAX_COLUMN && level.isLoaded(pos) && !level.getBlockState(pos).isAir(); i++) {
            queue(level, pos);
            pos = pos.above();
        }
    }

    @SubscribeEvent
    static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            queue(level, event.getPos());
            queue(level, event.getPos().above());
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        checkPending();
        Structures.tick(event.getServer().getAllLevels());
    }

    private static void checkPending() {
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
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || isFixed(state)) {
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
        Structures.clear();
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
                sink(level, pos, state);
            } else {
                checkColumn(level, pos);
            }
            return;
        }
        BlockPos base = columnBase(level, pos);
        if (CloudGround.supports(level, base)) {
            checkColumn(level, base);
        }
    }

    static boolean canDrop(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return isSubject(level, pos, state) && !(state.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below())));
    }

    private static boolean endsColumn(BlockState state) {
        return state.isAir() || state.getBlock() instanceof SkyHookBlock;
    }

    static BlockPos columnBase(ServerLevel level, BlockPos pos) {
        BlockPos base = pos;
        for (int i = 0; i < MAX_COLUMN && !endsColumn(level.getBlockState(base.below())); i++) {
            base = base.below();
        }
        return base;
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

    static boolean isFixed(BlockState state) {
        return state.getBlock().defaultDestroyTime() < 0.0F;
    }

    private static void checkColumn(ServerLevel level, BlockPos base) {
        List<BlockPos> column = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = base.mutable();
        for (int i = 0; i < MAX_COLUMN && level.isInsideBuildHeight(cursor); i++) {
            BlockState state = level.getBlockState(cursor);
            if (endsColumn(state)) {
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
            FallingBlockEntity falling = sink(level, pos, level.getBlockState(pos));
            falling.setPos(falling.getX(), pos.getY() - sinking, falling.getZ());
        }
        for (int i = sinking; i < column.size(); i++) {
            shift(level, column.get(i), column.get(i - sinking));
        }
        for (BlockPos vacated : column.subList(column.size() - sinking, column.size())) {
            level.getBlockState(vacated).updateNeighbourShapes(level, vacated, Block.UPDATE_ALL);
        }
        queueAll(level, column);
    }

    private static void shift(ServerLevel level, BlockPos from, BlockPos to) {
        BlockState state = level.getBlockState(from);
        CompoundTag data = blockData(level, from);
        Islands.removeQuietly(level, from);
        Islands.restoreOne(level, new SavedIsland.Entry(BlockPos.ZERO, state, data), to);
    }

    static boolean wouldSink(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isSubject(level, pos, state)) {
            return false;
        }
        BlockPos base = columnBase(level, pos);
        if (!CloudGround.supports(level, base)) {
            return false;
        }
        if (base.equals(pos) && CloudWeights.weight(state) > blockLimit(level, pos)) {
            return true;
        }
        List<Integer> weights = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = base.mutable();
        for (int i = 0; i < MAX_COLUMN && level.isInsideBuildHeight(cursor); i++) {
            BlockState carried = cursor.equals(pos) ? state : level.getBlockState(cursor);
            if (endsColumn(carried)) {
                break;
            }
            weights.add(CloudWeights.weight(carried));
            if (isFixed(carried)) {
                break;
            }
            cursor.move(0, 1, 0);
        }
        return CloudLoad.sinkCount(weights, columnLoad(level, base)) > 0;
    }

    static void collapse(ServerLevel level, List<BlockPos> positions) {
        List<BlockPos> upwards = new ArrayList<>(positions);
        upwards.sort(Comparator.comparingInt(BlockPos::getY));
        List<BlockState> states = new ArrayList<>(upwards.size());
        List<CompoundTag> data = new ArrayList<>(upwards.size());
        for (BlockPos pos : upwards) {
            states.add(level.getBlockState(pos));
            data.add(blockData(level, pos));
        }
        for (BlockPos pos : upwards) {
            Islands.removeQuietly(level, pos);
        }
        for (int i = 0; i < upwards.size(); i++) {
            FallingBlockEntity falling = FallingBlockEntity.fall(level, upwards.get(i), states.get(i));
            falling.blockData = data.get(i);
            if (SliServerConfig.debrisDamage()) {
                falling.setHurtsEntities(Debris.perBlock(CloudWeights.weight(states.get(i))), Debris.MAX_DAMAGE);
            }
        }
        for (int i = 0; i < upwards.size(); i++) {
            BlockPos pos = upwards.get(i);
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, states.get(i).getBlock());
        }
    }

    private static FallingBlockEntity sink(ServerLevel level, BlockPos pos, BlockState state) {
        CompoundTag data = blockData(level, pos);
        level.removeBlockEntity(pos);
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
        falling.blockData = data;
        falling.addTag(SINKING_TAG);
        return falling;
    }

    private static @Nullable CompoundTag blockData(ServerLevel level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());
    }
}
