package dev.leialoha.mods.sli.island;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class IslandCapture {
    public static final int MAX_BLOCKS = 4096;
    public static final int MAX_DISTANCE = 96;
    private static final int CELL_BLOCKS = (int) CloudLayout.CELL_SIZE;

    private IslandCapture() {
    }

    public static Result capture(Level level, CloudLayout layout, BlockPos anchor, int skyHeight) {
        return capture(level, List.of(new Footprint(layout, anchor)), anchor, skyHeight);
    }

    public static Result capture(Level level, List<Footprint> footprints, BlockPos anchor, int skyHeight) {
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> start = new LinkedHashSet<>();
        for (Footprint footprint : footprints) {
            start.addAll(seeds(footprint.layout(), footprint.anchor()));
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(start);
        List<BlockPos> island = new ArrayList<>();
        long maxDistanceSqr = (long) MAX_DISTANCE * MAX_DISTANCE;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            if (!visited.add(pos)) {
                continue;
            }
            if (!level.isLoaded(pos)) {
                return Result.refused(Problem.UNLOADED, pos);
            }
            if (level.getBlockState(pos).isAir()) {
                continue;
            }
            if (pos.getY() < skyHeight) {
                return Result.refused(Problem.GROUND, pos);
            }
            if (pos.distSqr(anchor) > maxDistanceSqr) {
                return Result.refused(Problem.TOO_FAR, pos);
            }
            if (island.size() >= MAX_BLOCKS) {
                return Result.refused(Problem.TOO_LARGE, pos);
            }
            island.add(pos.immutable());
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!visited.contains(next)) {
                    queue.add(next);
                }
            }
        }
        return new Result(List.copyOf(island), Problem.NONE, null);
    }

    public static Set<BlockPos> seeds(CloudLayout layout, BlockPos anchor) {
        Set<Long> footprint = new HashSet<>();
        for (CloudLayout.Cell cell : layout.cells()) {
            for (int dx = 0; dx < CELL_BLOCKS; dx++) {
                for (int dz = 0; dz < CELL_BLOCKS; dz++) {
                    footprint.add(columnKey(anchor.getX() + cell.x() * CELL_BLOCKS + dx, anchor.getZ() + cell.z() * CELL_BLOCKS + dz));
                }
            }
        }
        Set<BlockPos> seeds = new LinkedHashSet<>();
        for (long column : footprint) {
            int x = (int) (column >> 32);
            int z = (int) column;
            seeds.add(new BlockPos(x, anchor.getY(), z));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int sideX = x + side.getStepX();
                int sideZ = z + side.getStepZ();
                if (!footprint.contains(columnKey(sideX, sideZ))) {
                    seeds.add(new BlockPos(sideX, anchor.getY() - 1, sideZ));
                }
            }
        }
        return seeds;
    }

    private static long columnKey(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    public record Footprint(CloudLayout layout, BlockPos anchor) {
    }

    public enum Problem {
        NONE,
        GROUND,
        TOO_FAR,
        TOO_LARGE,
        UNLOADED
    }

    public record Result(List<BlockPos> blocks, Problem problem, BlockPos at) {
        static Result refused(Problem problem, BlockPos at) {
            return new Result(List.of(), problem, at.immutable());
        }

        public boolean accepted() {
            return this.problem == Problem.NONE;
        }
    }
}
