package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SliServerConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

public final class Structures {
    private static final int WARNING_PASS_TICKS = 5;
    private static final int SOLVED_PER_TICK = 1024;
    private static final int SCANNED_PER_PASS = 65536;
    private static final int CHANGES_PER_PASS = 16384;
    private static final int STAGES = 10;
    private static final int STRAIN_PERCENT = 80;
    private static final int MAX_PIECE = 4096;
    private static final int MAX_CRACKED = 64;

    private static final Map<ServerLevel, LinkedHashSet<BlockPos>> CHANGED = new IdentityHashMap<>();
    private static final Map<ServerLevel, List<Warning>> WARNINGS = new IdentityHashMap<>();
    private static final Map<ServerLevel, Long> NEXT_PASS = new IdentityHashMap<>();

    private static long changes;

    private Structures() {
    }

    private static final class Warning {
        final Set<BlockPos> failing;
        final Set<BlockPos> weak;
        long since;
        int stage = -1;

        Warning(Set<BlockPos> failing, Set<BlockPos> weak, long since) {
            this.failing = failing;
            this.weak = weak;
            this.since = since;
        }

        void continueFrom(Warning old) {
            if (old.since < this.since) {
                this.since = old.since;
                this.stage = old.stage;
            }
        }
    }

    enum Risk {
        SAFE,
        STRAINED,
        BREAKS
    }

    static long changes() {
        return changes;
    }

    static Risk preview(ServerLevel level, BlockPos pos, BlockState state) {
        if (pos.getY() < SliServerConfig.skyHeight() || state.isAir()) {
            return Risk.SAFE;
        }
        if (CloudGravity.wouldSink(level, pos, state)) {
            return Risk.BREAKS;
        }
        Structure.Scan scan = new Structure.Scan(level, pos.immutable(), state);
        List<Structure> structures = new ArrayList<>();
        scan.around(pos, structures);
        Risk risk = Risk.SAFE;
        for (Structure structure : structures) {
            if (structure.uncertain()) {
                continue;
            }
            if (IntStream.range(0, structure.size()).anyMatch(index -> !structure.paths.held(index)) || structure.paths.overload().any()) {
                return Risk.BREAKS;
            }
            if (structure.contains(pos) && structure.paths.strained(STRAIN_PERCENT)[structure.index(pos)]) {
                risk = Risk.STRAINED;
            }
        }
        return risk;
    }

    static void changed(ServerLevel level, BlockPos pos) {
        changes++;
        CHANGED.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(pos.immutable());
    }

    public static boolean cracking(ServerLevel level, BlockPos pos) {
        return WARNINGS.getOrDefault(level, List.of()).stream().anyMatch(warning -> warning.weak.contains(pos));
    }

    static void clear() {
        CHANGED.clear();
        WARNINGS.clear();
        NEXT_PASS.clear();
    }

    static void tick(Iterable<ServerLevel> levels) {
        for (ServerLevel level : levels) {
            List<Warning> warnings = WARNINGS.getOrDefault(level, List.of());
            long now = level.getGameTime();
            boolean due = CHANGED.containsKey(level) || !warnings.isEmpty() && now % WARNING_PASS_TICKS == 0;
            if (due && now >= NEXT_PASS.getOrDefault(level, Long.MIN_VALUE)) {
                pass(level, now);
            }
            for (Warning warning : WARNINGS.getOrDefault(level, List.of())) {
                show(level, warning, now);
            }
        }
    }

    private static void pass(ServerLevel level, long now) {
        List<Warning> removed = WARNINGS.remove(level);
        List<Warning> before = removed == null ? List.of() : removed;
        Structure.Scan scan = new Structure.Scan(level);
        List<Structure> structures = new ArrayList<>();
        for (Warning warning : before) {
            warning.failing.forEach(pos -> scan.collect(pos, structures));
        }
        LinkedHashSet<BlockPos> changed = CHANGED.getOrDefault(level, new LinkedHashSet<>());
        for (int i = 0; i < CHANGES_PER_PASS && scan.scanned() < SCANNED_PER_PASS && scan.hanging() < Structure.MAX_BLOCKS && !changed.isEmpty(); i++) {
            scan.around(changed.removeLast(), structures);
        }
        if (changed.isEmpty()) {
            CHANGED.remove(level);
        }
        NEXT_PASS.put(level, now + 1 + scan.hanging() / SOLVED_PER_TICK);
        List<Warning> after = new ArrayList<>();
        List<Set<BlockPos>> falling = new ArrayList<>();
        for (Structure structure : structures) {
            if (structure.uncertain()) {
                continue;
            }
            falling.addAll(structure.groups(index -> !structure.paths.held(index)));
            LoadPaths.Overload overload = structure.paths.overload();
            if (!overload.any()) {
                continue;
            }
            for (Set<BlockPos> failing : structure.groups(index -> overload.failing()[index])) {
                Set<BlockPos> weak = new LinkedHashSet<>(failing);
                weak.removeIf(pos -> !overload.weak()[structure.index(pos)]);
                Warning warning = new Warning(failing, weak, now);
                before.stream().filter(old -> old.weak.stream().anyMatch(failing::contains)).forEach(warning::continueFrom);
                if (now - warning.since >= SliServerConfig.warningTicks()) {
                    falling.add(failing);
                } else {
                    after.add(warning);
                }
            }
        }
        fade(level, before, after);
        if (!after.isEmpty()) {
            WARNINGS.put(level, after);
        }
        falling.forEach(group -> drop(level, group));
    }

    static Map<BlockPos, Integer> stress(ServerLevel level, BlockPos center, int radius, int height, int levels) {
        Structure.Scan scan = new Structure.Scan(level);
        List<Structure> structures = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -height, -radius), center.offset(radius, height, radius))) {
            if (level.isLoaded(pos) && !level.getBlockState(pos).isAir()) {
                scan.collect(pos.immutable(), structures);
            }
        }
        Map<BlockPos, Integer> stress = new HashMap<>();
        for (Structure structure : structures) {
            if (structure.uncertain()) {
                continue;
            }
            int[] loads = structure.paths.stress(levels);
            for (int i = 0; i < loads.length; i++) {
                BlockPos pos = structure.pos(i);
                if (Math.abs(pos.getX() - center.getX()) <= radius && Math.abs(pos.getZ() - center.getZ()) <= radius && Math.abs(pos.getY() - center.getY()) <= height) {
                    stress.put(pos, loads[i]);
                }
            }
        }
        return stress;
    }

    private static void fade(ServerLevel level, List<Warning> before, List<Warning> after) {
        Set<BlockPos> kept = new HashSet<>();
        after.forEach(warning -> kept.addAll(warning.failing));
        for (Warning warning : before) {
            for (BlockPos pos : warning.failing) {
                if (!kept.contains(pos)) {
                    level.destroyBlockProgress(crackId(pos), pos, -1);
                }
            }
        }
    }

    private static int crackId(BlockPos pos) {
        return Long.hashCode(pos.asLong()) | Integer.MIN_VALUE;
    }

    private static void show(ServerLevel level, Warning warning, long now) {
        int stage = (int) Math.clamp((now - warning.since) * STAGES / Math.max(1, SliServerConfig.warningTicks()), 0, STAGES - 1);
        if (stage == warning.stage) {
            return;
        }
        warning.stage = stage;
        int shown = 0;
        for (BlockPos pos : warning.failing) {
            if (warning.weak.contains(pos)) {
                level.destroyBlockProgress(crackId(pos), pos, stage);
                shed(level, pos, 2 + stage * 2);
            } else if (shown++ < MAX_CRACKED) {
                level.destroyBlockProgress(crackId(pos), pos, stage / 2);
            }
        }
        if (stage % 3 == 0 && !warning.weak.isEmpty()) {
            BlockPos at = warning.weak.iterator().next();
            level.playSound(null, at, SoundEvents.CREAKING_AMBIENT, SoundSource.BLOCKS, 0.5F + stage * 0.05F, 0.7F + stage * 0.05F);
        }
    }

    private static void shed(ServerLevel level, BlockPos pos, int count) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, count, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private static void drop(ServerLevel level, Set<BlockPos> group) {
        List<BlockPos> piece = group.stream().filter(pos -> CloudGravity.canDrop(level, pos)).toList();
        if (piece.size() == 1) {
            CloudGravity.fall(level, piece.getFirst(), level.getBlockState(piece.getFirst()), false);
            return;
        }
        for (int i = 0; i < piece.size(); i += MAX_PIECE) {
            FallingPieces.launch(level, piece.subList(i, Math.min(piece.size(), i + MAX_PIECE)));
        }
    }
}
