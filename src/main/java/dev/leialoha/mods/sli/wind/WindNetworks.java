package dev.leialoha.mods.sli.wind;

import dev.leialoha.mods.sli.condenser.CloudCondensers;
import dev.leialoha.mods.sli.hook.SkyHookBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.machine.MachineRegistry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class WindNetworks {
    public static final int BREEZE_WIND = 8;
    public static final MachineRegistry TRANSFORMERS = new MachineRegistry((level, pos) -> {
        if (level instanceof ServerLevel serverLevel) {
            invalidate(serverLevel);
        }
    });
    public static final MachineRegistry CHANNELS = new MachineRegistry((level, pos) -> {
        if (level instanceof ServerLevel serverLevel) {
            invalidate(serverLevel);
        }
    });
    private static final Network NONE = new Network(0, 0, true);
    private static final Map<ServerLevel, Snapshot> SNAPSHOTS = new WeakHashMap<>();

    private WindNetworks() {
    }

    public static void invalidate(ServerLevel level) {
        SNAPSHOTS.remove(level);
    }

    public static Network network(ServerLevel level, BlockPos pos) {
        return snapshot(level).networks.getOrDefault(pos, NONE);
    }

    public static Supply supply(ServerLevel level, BlockPos pos) {
        Snapshot snapshot = snapshot(level);
        if (snapshot.powered.contains(pos)) {
            return Supply.POWERED;
        }
        return snapshot.networks.getOrDefault(pos, NONE).partial() ? Supply.UNKNOWN : Supply.SHORT;
    }

    private static Snapshot snapshot(ServerLevel level) {
        Snapshot cached = SNAPSHOTS.get(level);
        if (cached == null || cached.time != level.getGameTime()) {
            cached = compute(level);
            SNAPSHOTS.put(level, cached);
        }
        return cached;
    }

    private static Snapshot compute(ServerLevel level) {
        Map<BlockPos, Network> networks = new HashMap<>();
        Set<BlockPos> powered = new HashSet<>();
        Set<BlockPos> starts = new LinkedHashSet<>(TRANSFORMERS.loaded(level));
        starts.addAll(CloudCondensers.REGISTRY.loaded(level));
        starts.addAll(CHANNELS.loaded(level));
        for (BlockPos start : starts) {
            if (!networks.containsKey(start) && conducts(level, start)) {
                solve(level, start, networks, powered);
            }
        }
        return new Snapshot(level.getGameTime(), networks, powered);
    }

    private static void solve(ServerLevel level, BlockPos start, Map<BlockPos, Network> networks, Set<BlockPos> powered) {
        Map<BlockPos, List<BlockPos>> links = new LinkedHashMap<>();
        Deque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        links.put(start, List.of());
        boolean partial = false;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            List<BlockPos> next = new ArrayList<>();
            partial |= collect(level, pos, next);
            links.put(pos, next);
            for (BlockPos other : next) {
                if (links.putIfAbsent(other, List.of()) == null) {
                    queue.add(other);
                }
            }
        }
        List<BlockPos> sources = links.keySet().stream()
                .filter(pos -> level.getBlockEntity(pos) instanceof BreezeTransformerBlockEntity transformer && transformer.running())
                .toList();
        int made = sources.size() * BREEZE_WIND;
        int used = 0;
        Map<BlockPos, Integer> distances = distances(sources, links);
        List<BlockPos> consumers = distances.keySet().stream()
                .filter(pos -> level.getBlockEntity(pos) instanceof WindConsumer consumer && consumer.wantsWind(level, pos))
                .sorted(Comparator.<BlockPos, Boolean>comparing(pos -> ((WindConsumer) level.getBlockEntity(pos)).yieldsToOthers())
                        .thenComparingInt(distances::get).thenComparing(Comparator.naturalOrder()))
                .toList();
        for (BlockPos pos : consumers) {
            int demand = ((WindConsumer) level.getBlockEntity(pos)).windDemand();
            if (used + demand <= made) {
                used += demand;
                powered.add(pos);
            }
        }
        Network network = new Network(made, used, partial);
        links.keySet().forEach(pos -> networks.put(pos, network));
    }

    private static Map<BlockPos, Integer> distances(List<BlockPos> sources, Map<BlockPos, List<BlockPos>> links) {
        Map<BlockPos, Integer> distances = new LinkedHashMap<>();
        sources.forEach(pos -> distances.put(pos, 0));
        Deque<BlockPos> queue = new ArrayDeque<>(sources);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            for (BlockPos other : links.get(pos)) {
                if (distances.putIfAbsent(other, distances.get(pos) + 1) == null) {
                    queue.add(other);
                }
            }
        }
        return distances;
    }

    private static boolean collect(ServerLevel level, BlockPos pos, List<BlockPos> next) {
        boolean partial = false;
        for (Direction side : Direction.values()) {
            BlockPos other = pos.relative(side);
            if (!level.isLoaded(other)) {
                partial |= level.isInsideBuildHeight(other);
            } else if (conducts(level, other)) {
                next.add(other);
            }
        }
        if (level.getBlockEntity(pos) instanceof SkyHookBlockEntity hook) {
            for (BlockPos other : hook.links()) {
                if (!level.isLoaded(other)) {
                    partial = true;
                } else if (SkyHooks.linked(level, pos, other)) {
                    next.add(other);
                }
            }
        }
        return partial;
    }

    private static boolean conducts(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof BreezeTransformerBlockEntity || blockEntity instanceof WindConsumer
                || blockEntity instanceof SkyHookBlockEntity;
    }

    public enum Supply {
        POWERED,
        SHORT,
        UNKNOWN
    }

    public record Network(int made, int used, boolean partial) {
        public int spare() {
            return this.made - this.used;
        }
    }

    private record Snapshot(long time, Map<BlockPos, Network> networks, Set<BlockPos> powered) {
    }
}
