package dev.leialoha.mods.sli.platform;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;

public record CloudLayout(List<Cell> cells) {
    public static final int MAX_CELLS = 32;
    public static final int MAX_TOTAL_CELLS = 1024;
    public static final int MAX_REACH = 48;
    public static final float CELL_SIZE = 2.0F;
    public static final float THICKNESS = 0.25F;

    private static final int CORE_MIN = -2;
    private static final int CORE_MAX = 1;

    public static final Codec<CloudLayout> CODEC = Cell.CODEC.listOf(0, MAX_CELLS).xmap(CloudLayout::new, CloudLayout::cells);
    public static final StreamCodec<RegistryFriendlyByteBuf, CloudLayout> STREAM_CODEC =
            Cell.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CELLS)).map(CloudLayout::new, CloudLayout::cells).cast();

    public CloudLayout {
        cells = List.copyOf(cells);
        if (cells.size() > MAX_TOTAL_CELLS) {
            throw new IllegalArgumentException("Cloud layout has " + cells.size() + " cells, max is " + MAX_TOTAL_CELLS);
        }
    }

    public static long seed(long worldSeed, UUID owner) {
        long mixed = worldSeed;
        mixed = mixed * 0x9E3779B97F4A7C15L + owner.getMostSignificantBits();
        mixed = mixed * 0x9E3779B97F4A7C15L + owner.getLeastSignificantBits();
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        return mixed ^ (mixed >>> 31);
    }

    public static CloudLayout generate(long worldSeed, UUID owner) {
        RandomSource random = RandomSource.create(seed(worldSeed, owner));
        Set<Cell> cells = new LinkedHashSet<>();

        for (int x = CORE_MIN; x <= CORE_MAX; x++) {
            for (int z = CORE_MIN; z <= CORE_MAX; z++) {
                boolean corner = (x == CORE_MIN || x == CORE_MAX) && (z == CORE_MIN || z == CORE_MAX);
                if (!corner || random.nextBoolean()) {
                    cells.add(new Cell(x, z));
                }
            }
        }

        int bumps = 2 + random.nextInt(3);
        for (int i = 0; i < bumps; i++) {
            int along = CORE_MIN + random.nextInt(CORE_MAX - CORE_MIN + 1);
            cells.add(switch (random.nextInt(4)) {
                case 0 -> new Cell(CORE_MIN - 1, along);
                case 1 -> new Cell(CORE_MAX + 1, along);
                case 2 -> new Cell(along, CORE_MIN - 1);
                default -> new Cell(along, CORE_MAX + 1);
            });
        }

        int satellites = 2 + random.nextInt(2);
        float startAngle = random.nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < satellites; i++) {
            float angle = startAngle + i * Mth.TWO_PI / satellites + (random.nextFloat() - 0.5F) * 0.8F;
            int distance = 5 + random.nextInt(2);
            Cell origin = new Cell(Math.round(Mth.cos(angle) * distance), Math.round(Mth.sin(angle) * distance));
            List<Cell> satellite = new ArrayList<>();
            satellite.add(origin);
            int size = 1 + random.nextInt(3);
            while (satellite.size() < size) {
                Cell from = satellite.get(random.nextInt(satellite.size()));
                Cell next = switch (random.nextInt(4)) {
                    case 0 -> new Cell(from.x() + 1, from.z());
                    case 1 -> new Cell(from.x() - 1, from.z());
                    case 2 -> new Cell(from.x(), from.z() + 1);
                    default -> new Cell(from.x(), from.z() - 1);
                };
                if (!satellite.contains(next)) {
                    satellite.add(next);
                }
            }
            cells.addAll(satellite);
        }

        return new CloudLayout(new ArrayList<>(cells));
    }

    public double centerX(Cell cell) {
        return (cell.x() + 0.5) * CELL_SIZE;
    }

    public double centerZ(Cell cell) {
        return (cell.z() + 0.5) * CELL_SIZE;
    }

    public float windAngle() {
        long hash = 0x632BE59BD9B4E019L;
        for (Cell cell : this.cells) {
            hash = (hash ^ (cell.x() * 0x9E3779B1L + cell.z())) * 0xBF58476D1CE4E5B9L;
        }
        hash ^= hash >>> 31;
        return (float) ((hash >>> 11) * 0x1.0p-53 * Mth.TWO_PI);
    }

    public double radius() {
        int extent = 0;
        for (Cell cell : this.cells) {
            extent = Math.max(extent, Math.max(Math.abs(cell.x()), Math.abs(cell.z())) + 1);
        }
        return extent * CELL_SIZE;
    }

    public record Cell(int x, int z) {
        public static final Codec<Cell> CODEC = Codec.INT.listOf(2, 2)
                .xmap(list -> new Cell(list.get(0), list.get(1)), cell -> List.of(cell.x(), cell.z()));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cell> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Cell::x,
                ByteBufCodecs.VAR_INT, Cell::z,
                Cell::new);
    }
}
