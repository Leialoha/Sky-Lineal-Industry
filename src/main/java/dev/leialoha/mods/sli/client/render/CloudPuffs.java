package dev.leialoha.mods.sli.client.render;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

final class CloudPuffs {
    static final float REACH = 1.5F;
    static final float DEPTH = 4.5F;
    static final int TOP_LAYER = -1;
    private static final float SECOND_LAYER_CHANCE = 0.4F;
    private static final float THIRD_LAYER_CHANCE = 0.45F;

    private CloudPuffs() {
    }

    static List<Puff> generate(CloudLayout layout) {
        List<CloudLayout.Cell> cells = layout.cells();
        int size = (int) CloudLayout.CELL_SIZE;
        Set<Long> top = new LinkedHashSet<>();
        for (CloudLayout.Cell cell : cells) {
            for (int dz = 0; dz < size; dz++) {
                for (int dx = 0; dx < size; dx++) {
                    top.add(BlockPos.asLong(cell.x() * size + dx, TOP_LAYER, cell.z() * size + dz));
                }
            }
        }
        fillHoles(top);
        RandomSource random = RandomSource.create(seed(cells));
        List<Puff> puffs = new ArrayList<>();
        for (long key : top) {
            int x = BlockPos.getX(key);
            int z = BlockPos.getZ(key);
            puffs.add(new Puff(x, TOP_LAYER, z));
            boolean interior = top.contains(BlockPos.asLong(x + 1, TOP_LAYER, z))
                    && top.contains(BlockPos.asLong(x - 1, TOP_LAYER, z))
                    && top.contains(BlockPos.asLong(x, TOP_LAYER, z + 1))
                    && top.contains(BlockPos.asLong(x, TOP_LAYER, z - 1));
            if (interior || random.nextFloat() < SECOND_LAYER_CHANCE) {
                puffs.add(new Puff(x, TOP_LAYER - 1, z));
                if (interior && random.nextFloat() < THIRD_LAYER_CHANCE) {
                    puffs.add(new Puff(x, TOP_LAYER - 2, z));
                }
            }
        }
        return List.copyOf(puffs);
    }

    private static void fillHoles(Set<Long> top) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long key : top) {
            minX = Math.min(minX, BlockPos.getX(key));
            minZ = Math.min(minZ, BlockPos.getZ(key));
            maxX = Math.max(maxX, BlockPos.getX(key));
            maxZ = Math.max(maxZ, BlockPos.getZ(key));
        }
        if (minX > maxX) {
            return;
        }
        minX--;
        minZ--;
        maxX++;
        maxZ++;
        Set<Long> outside = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = BlockPos.asLong(minX, TOP_LAYER, minZ);
        outside.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            long key = queue.poll();
            int x = BlockPos.getX(key);
            int z = BlockPos.getZ(key);
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + step[0];
                int nz = z + step[1];
                long next = BlockPos.asLong(nx, TOP_LAYER, nz);
                if (nx < minX || nx > maxX || nz < minZ || nz > maxZ || top.contains(next) || !outside.add(next)) {
                    continue;
                }
                queue.add(next);
            }
        }
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                long key = BlockPos.asLong(x, TOP_LAYER, z);
                if (!outside.contains(key)) {
                    top.add(key);
                }
            }
        }
    }

    static long seed(List<CloudLayout.Cell> cells) {
        long hash = 0x9E3779B97F4A7C15L;
        for (CloudLayout.Cell cell : cells) {
            hash = (hash ^ (cell.x() * 73856093L) ^ (cell.z() * 19349663L)) * 0xBF58476D1CE4E5B9L;
            hash ^= hash >>> 31;
        }
        return hash;
    }

    record Puff(int x, int y, int z) {
    }
}
