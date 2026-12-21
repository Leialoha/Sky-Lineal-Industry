package dev.leialoha.mods.sli.condenser;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class CloudGrowth {
    public static final int REACH = CloudLayout.MAX_REACH - 4;
    public static final int ISLANDS = 4;
    public static final int ISLAND_CELLS = 30;
    public static final int ISLAND_REACH = 12;
    public static final int ISLAND_MIN_DISTANCE = 48;
    public static final int ISLAND_MAX_DISTANCE = 80;
    public static final int ISLAND_MIN_RISE = 4;
    public static final int ISLAND_MAX_RISE = 12;
    private static final long ISLAND_SALT = 0x2545F4914F6CDD1DL;
    private static final float ISLAND_BODY_CHANCE = 0.7F;
    private static final Map<IslandKey, List<Island>> ISLAND_CACHE = new ConcurrentHashMap<>();
    private static final long SALT = 0x5DEECE66DL;
    private static final int BODY_START = 3;
    private static final float BODY_CHANCE = 0.6F;
    private static final int SATELLITE_START = 6;
    private static final int SATELLITE_STEP = 3;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final Map<Key, List<CloudLayout.Cell>> CACHE = new ConcurrentHashMap<>();

    private CloudGrowth() {
    }

    public static List<CloudLayout.Cell> sequence(long worldSeed, UUID owner, CloudLayout root) {
        if (CACHE.size() > 64) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(new Key(worldSeed, owner, Set.copyOf(root.cells())), key -> generate(worldSeed, owner, root));
    }

    static List<CloudLayout.Cell> generate(long worldSeed, UUID owner, CloudLayout root) {
        RandomSource random = RandomSource.create(CloudLayout.seed(worldSeed, owner) ^ SALT);
        Set<CloudLayout.Cell> body = new HashSet<>(root.cells());
        Set<CloudLayout.Cell> taken = new HashSet<>(root.cells());
        List<CloudLayout.Cell> order = new ArrayList<>();
        for (int ring = 1; SATELLITE_START + SATELLITE_STEP * (ring - 1) <= REACH / 2; ring++) {
            float bodyRadius = BODY_START + ring;
            List<CloudLayout.Cell> grown = new ArrayList<>();
            int span = (int) Math.ceil(bodyRadius) + 1;
            for (int z = -span; z <= span; z++) {
                for (int x = -span; x <= span; x++) {
                    CloudLayout.Cell cell = new CloudLayout.Cell(x, z);
                    float distance = distance(cell);
                    if (distance > bodyRadius || taken.contains(cell) || !touches(cell, body) || !withinReach(cell)) {
                        continue;
                    }
                    if (random.nextFloat() < BODY_CHANCE) {
                        grown.add(cell);
                    }
                }
            }
            grown.sort(Comparator.comparingDouble(CloudGrowth::distance).thenComparingInt(CloudLayout.Cell::z).thenComparingInt(CloudLayout.Cell::x));
            for (CloudLayout.Cell cell : grown) {
                body.add(cell);
                taken.add(cell);
                order.add(cell);
            }
            int satellites = 1 + ring;
            int radius = SATELLITE_START + SATELLITE_STEP * (ring - 1);
            float start = random.nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < satellites; i++) {
                float angle = start + i * Mth.TWO_PI / satellites + (random.nextFloat() - 0.5F) * 0.6F;
                int distance = radius + random.nextInt(2);
                CloudLayout.Cell origin = new CloudLayout.Cell(Math.round(Mth.cos(angle) * distance), Math.round(Mth.sin(angle) * distance));
                int size = 2 + random.nextInt(2 + ring);
                List<CloudLayout.Cell> satellite = new ArrayList<>();
                if (fits(origin, taken)) {
                    satellite.add(origin);
                }
                int attempts = size * 8;
                while (!satellite.isEmpty() && satellite.size() < size && attempts-- > 0) {
                    CloudLayout.Cell from = satellite.get(random.nextInt(satellite.size()));
                    int[] side = SIDES[random.nextInt(SIDES.length)];
                    CloudLayout.Cell next = new CloudLayout.Cell(from.x() + side[0], from.z() + side[1]);
                    if (!satellite.contains(next) && fits(next, taken)) {
                        satellite.add(next);
                    }
                }
                for (CloudLayout.Cell cell : satellite) {
                    taken.add(cell);
                    order.add(cell);
                }
            }
        }
        return List.copyOf(order);
    }

    private static boolean fits(CloudLayout.Cell cell, Set<CloudLayout.Cell> taken) {
        return withinReach(cell) && !taken.contains(cell) && !touches(cell, taken);
    }

    private static boolean touches(CloudLayout.Cell cell, Set<CloudLayout.Cell> cells) {
        for (int[] side : SIDES) {
            if (cells.contains(new CloudLayout.Cell(cell.x() + side[0], cell.z() + side[1]))) {
                return true;
            }
        }
        return false;
    }

    static float distance(CloudLayout.Cell cell) {
        float x = cell.x() + 0.5F;
        float z = cell.z() + 0.5F;
        return Mth.sqrt(x * x + z * z);
    }

    public static boolean withinReach(CloudLayout.Cell cell) {
        long x = cell.x() * 2L + 1L;
        long z = cell.z() * 2L + 1L;
        return x * x + z * z <= (long) REACH * REACH;
    }

    public static List<Island> islands(long worldSeed, UUID owner) {
        if (ISLAND_CACHE.size() > 64) {
            ISLAND_CACHE.clear();
        }
        return ISLAND_CACHE.computeIfAbsent(new IslandKey(worldSeed, owner), key -> generateIslands(worldSeed, owner));
    }

    static List<Island> generateIslands(long worldSeed, UUID owner) {
        RandomSource random = RandomSource.create(CloudLayout.seed(worldSeed, owner) ^ ISLAND_SALT);
        float start = random.nextFloat() * Mth.TWO_PI;
        List<Island> islands = new ArrayList<>();
        for (int i = 0; i < ISLANDS; i++) {
            float angle = start + i * Mth.TWO_PI / ISLANDS + (random.nextFloat() - 0.5F) * 0.8F;
            int distance = ISLAND_MIN_DISTANCE + random.nextInt(ISLAND_MAX_DISTANCE - ISLAND_MIN_DISTANCE + 1);
            int rise = ISLAND_MIN_RISE + random.nextInt(ISLAND_MAX_RISE - ISLAND_MIN_RISE + 1);
            BlockPos offset = new BlockPos(Math.round(Mth.cos(angle) * distance), rise, Math.round(Mth.sin(angle) * distance));
            islands.add(new Island(i, offset, islandCells(random)));
        }
        return List.copyOf(islands);
    }

    private static List<CloudLayout.Cell> islandCells(RandomSource random) {
        CloudLayout.Cell origin = new CloudLayout.Cell(0, 0);
        Set<CloudLayout.Cell> body = new HashSet<>(List.of(origin));
        Set<CloudLayout.Cell> taken = new HashSet<>(body);
        List<CloudLayout.Cell> order = new ArrayList<>(List.of(origin));
        int span = ISLAND_REACH / (int) CloudLayout.CELL_SIZE;
        for (int ring = 1; ring <= span && order.size() < ISLAND_CELLS; ring++) {
            float radius = ring + 0.5F;
            List<CloudLayout.Cell> grown = new ArrayList<>();
            for (int z = -ring - 1; z <= ring + 1; z++) {
                for (int x = -ring - 1; x <= ring + 1; x++) {
                    CloudLayout.Cell cell = new CloudLayout.Cell(x, z);
                    if (distance(cell) <= radius && !taken.contains(cell) && touches(cell, body) && withinIsland(cell)
                            && random.nextFloat() < ISLAND_BODY_CHANCE) {
                        grown.add(cell);
                    }
                }
            }
            grown.sort(Comparator.comparingDouble(CloudGrowth::distance).thenComparingInt(CloudLayout.Cell::z).thenComparingInt(CloudLayout.Cell::x));
            for (CloudLayout.Cell cell : grown) {
                body.add(cell);
                taken.add(cell);
                order.add(cell);
            }
            if (ring >= 2) {
                float angle = random.nextFloat() * Mth.TWO_PI;
                int distance = ring + 2;
                CloudLayout.Cell puff = new CloudLayout.Cell(Math.round(Mth.cos(angle) * distance), Math.round(Mth.sin(angle) * distance));
                if (withinIsland(puff) && fitsIsland(puff, taken)) {
                    List<CloudLayout.Cell> cells = new ArrayList<>(List.of(puff));
                    int size = 2 + random.nextInt(2);
                    int attempts = size * 8;
                    while (cells.size() < size && attempts-- > 0) {
                        CloudLayout.Cell from = cells.get(random.nextInt(cells.size()));
                        int[] side = SIDES[random.nextInt(SIDES.length)];
                        CloudLayout.Cell next = new CloudLayout.Cell(from.x() + side[0], from.z() + side[1]);
                        if (!cells.contains(next) && withinIsland(next) && fitsIsland(next, taken)) {
                            cells.add(next);
                        }
                    }
                    taken.addAll(cells);
                    order.addAll(cells);
                }
            }
        }
        return List.copyOf(order.subList(0, Math.min(ISLAND_CELLS, order.size())));
    }

    private static boolean fitsIsland(CloudLayout.Cell cell, Set<CloudLayout.Cell> taken) {
        return !taken.contains(cell) && !touches(cell, taken);
    }

    public static boolean withinIsland(CloudLayout.Cell cell) {
        long x = cell.x() * 2L + 1L;
        long z = cell.z() * 2L + 1L;
        return x * x + z * z <= (long) ISLAND_REACH * ISLAND_REACH;
    }

    public record Island(int index, BlockPos offset, List<CloudLayout.Cell> cells) {
    }

    private record Key(long seed, UUID owner, Set<CloudLayout.Cell> root) {
    }

    private record IslandKey(long seed, UUID owner) {
    }
}
