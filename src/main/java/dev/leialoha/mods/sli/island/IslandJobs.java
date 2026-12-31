package dev.leialoha.mods.sli.island;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.platform.CloudLayout;
import dev.leialoha.mods.sli.weight.CloudGravity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class IslandJobs {
    private static final Map<UUID, Job<?>> JOBS = new LinkedHashMap<>();

    private IslandJobs() {
    }

    public static boolean busy(UUID owner) {
        return JOBS.containsKey(owner);
    }

    public static boolean holds(ServerLevel level, BlockPos pos) {
        for (Job<?> job : JOBS.values()) {
            if (job instanceof BreakJob breaking && breaking.level == level && breaking.remaining.contains(pos)) {
                return true;
            }
            if (job instanceof BuildJob building && building.level == level && building.positions.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    public static void startBreak(ServerLevel level, UUID owner, Entity platform, CloudLayout layout, int grown, int density, BlockPos anchor, List<BlockPos> blocks, @Nullable Runnable then) {
        Random random = new Random(level.getRandom().nextLong());
        JOBS.put(owner, new BreakJob(level, owner, platform, layout, grown, density, anchor, IslandSchedule.breakOrder(blocks, random), then));
    }

    public static void startBuild(ServerLevel level, UUID owner, BlockPos anchor, SavedIsland island) {
        Random random = new Random(level.getRandom().nextLong());
        List<SavedIsland.Entry> order = IslandSchedule.buildOrder(island.blocks(), entry -> entry.offset().getY(), random);
        JOBS.put(owner, new BuildJob(level, owner, anchor, order));
    }

    public static void finish(UUID owner) {
        Job<?> job = JOBS.remove(owner);
        if (job != null) {
            job.drain();
            job.complete();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) {
            return;
        }
        for (Job<?> job : new ArrayList<>(JOBS.values())) {
            if (job.advance() && JOBS.remove(job.owner, job)) {
                job.complete();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        while (!JOBS.isEmpty()) {
            finish(JOBS.keySet().iterator().next());
        }
    }

    private abstract static class Job<T> {
        final ServerLevel level;
        final UUID owner;
        final List<T> order;
        private int ticks;
        private int done;

        Job(ServerLevel level, UUID owner, List<T> order) {
            this.level = level;
            this.owner = owner;
            this.order = order;
        }

        boolean advance() {
            this.ticks++;
            int target = IslandSchedule.doneBy(this.order.size(), this.ticks);
            while (this.done < target) {
                this.step(this.order.get(this.done++));
            }
            return this.done >= this.order.size();
        }

        void drain() {
            while (this.done < this.order.size()) {
                this.step(this.order.get(this.done++));
            }
        }

        abstract void step(T item);

        abstract void complete();
    }

    private static final class BreakJob extends Job<BlockPos> {
        private final Entity platform;
        private final CloudLayout layout;
        private final int grown;
        private final int density;
        private final BlockPos anchor;
        private final List<SavedIsland.Entry> removed = new ArrayList<>();
        private final Set<BlockPos> remaining;
        private final @Nullable Runnable then;

        BreakJob(ServerLevel level, UUID owner, Entity platform, CloudLayout layout, int grown, int density, BlockPos anchor, List<BlockPos> order, @Nullable Runnable then) {
            super(level, owner, order);
            this.platform = platform;
            this.layout = layout;
            this.grown = grown;
            this.density = density;
            this.anchor = anchor;
            this.then = then;
            this.remaining = new HashSet<>(order);
        }

        @Override
        void step(BlockPos pos) {
            this.remaining.remove(pos);
            if (this.level.getBlockState(pos).isAir()) {
                return;
            }
            this.removed.add(Islands.entry(this.level, this.anchor, pos));
            Islands.removeOne(this.level, pos);
        }

        @Override
        void complete() {
            try {
                if (this.removed.isEmpty()) {
                    Islands.forget(this.level.getServer(), this.owner);
                } else {
                    Islands.save(this.level.getServer(), this.owner, new SavedIsland(this.layout, this.removed, this.grown, this.density));
                }
            } catch (IOException exception) {
                SkyLinealIndustry.LOGGER.error("Could not rewrite the island of {}; the snapshot taken before dissolving is kept", this.owner, exception);
            }
            this.platform.discard();
            if (this.then != null) {
                this.then.run();
            }
        }
    }

    private static final class BuildJob extends Job<SavedIsland.Entry> {
        private final BlockPos anchor;
        private final Set<BlockPos> positions = new HashSet<>();

        BuildJob(ServerLevel level, UUID owner, BlockPos anchor, List<SavedIsland.Entry> order) {
            super(level, owner, order);
            this.anchor = anchor;
            for (SavedIsland.Entry entry : order) {
                this.positions.add(anchor.offset(entry.offset()));
            }
        }

        @Override
        void step(SavedIsland.Entry entry) {
            BlockPos pos = this.anchor.offset(entry.offset());
            if (this.level.getBlockState(pos).isAir()) {
                Islands.restoreOne(this.level, entry, pos);
            } else {
                Islands.dropAsItem(this.level, entry, pos);
            }
        }

        @Override
        void complete() {
            List<BlockPos> placed = new ArrayList<>(this.order.size());
            for (SavedIsland.Entry entry : this.order) {
                placed.add(this.anchor.offset(entry.offset()));
            }
            CloudCondensers.settle(this.level, placed);
            for (SavedIsland.Entry entry : this.order) {
                CloudGravity.queue(this.level, this.anchor.offset(entry.offset()));
            }
            try {
                Islands.forget(this.level.getServer(), this.owner);
            } catch (IOException exception) {
                SkyLinealIndustry.LOGGER.error("Built the island of {} but could not delete its save file", this.owner, exception);
            }
        }
    }
}
