package dev.leialoha.mods.sli.client.render;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

final class CloudMesher {
    static final int REGION_REACH = 2;
    static final int VERTEX_STRIDE = 6;
    private static final int PER_BLOCK = 3;
    private static final float STEP = 1.0F / PER_BLOCK;
    private static final int PAD = 2;
    static final float SOLID_ISO = 0.5F;
    static final float MIST_ISO = 0.18F;
    private static final float TOP_LIMIT = 0.6F;
    private static final float TOP_SOFTNESS = 0.45F;
    private static final float DOME_CHANCE = 0.55F;
    private static final float BLOCKED = -3.0F;
    private static final float PUSH_MARGIN = 0.005F;
    private static final float SIDE_BULGE_CHANCE = 0.3F;
    private static final float HANG_CHANCE = 0.35F;
    private static final int[][] EDGES = {
            {0, 1}, {2, 3}, {4, 5}, {6, 7},
            {0, 2}, {1, 3}, {4, 6}, {5, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private CloudMesher() {
    }

    record Blob(long cell, float x, float y, float z, float radius) {
    }

    record Mesh(float[] solid, Field field) {
        static final Mesh EMPTY = new Mesh(new float[0], null);

        float density(float x, float y, float z) {
            return this.field == null ? 0.0F : this.field.sample(x, y, z);
        }
    }

    record Field(int originX, int originY, int originZ, int sizeX, int sizeY, int sizeZ, float[] values) {
        float sample(float x, float y, float z) {
            float u = x / STEP - 0.5F - this.originX;
            float v = y / STEP - 0.5F - this.originY;
            float w = z / STEP - 0.5F - this.originZ;
            int i = Mth.floor(u);
            int j = Mth.floor(v);
            int k = Mth.floor(w);
            if (i < 0 || j < 0 || k < 0 || i + 1 >= this.sizeX || j + 1 >= this.sizeY || k + 1 >= this.sizeZ) {
                return 0.0F;
            }
            float fu = u - i;
            float fv = v - j;
            float fw = w - k;
            float result = 0.0F;
            for (int c = 0; c < 8; c++) {
                int di = c & 1;
                int dj = (c >> 1) & 1;
                int dk = (c >> 2) & 1;
                float weight = (di == 1 ? fu : 1.0F - fu) * (dj == 1 ? fv : 1.0F - fv) * (dk == 1 ? fw : 1.0F - fw);
                result += weight * this.values[((k + dk) * this.sizeY + (j + dj)) * this.sizeX + (i + di)];
            }
            return result;
        }
    }

    static List<Blob> blobs(List<CloudPuffs.Puff> voxels, long seed) {
        Set<Long> solid = new HashSet<>();
        for (CloudPuffs.Puff voxel : voxels) {
            solid.add(BlockPos.asLong(voxel.x(), voxel.y(), voxel.z()));
        }
        List<Blob> blobs = new ArrayList<>();
        for (CloudPuffs.Puff voxel : voxels) {
            long cell = BlockPos.asLong(voxel.x(), voxel.y(), voxel.z());
            RandomSource random = RandomSource.create(cell * 0x9E3779B97F4A7C15L ^ seed);
            float baseX = voxel.x() + 0.5F;
            float baseY = voxel.y() + 0.5F;
            float baseZ = voxel.z() + 0.5F;
            float x = baseX;
            float y = baseY;
            float z = baseZ;
            float radius = range(random, 0.95F, 1.2F);
            boolean top = !solid.contains(BlockPos.asLong(voxel.x(), voxel.y() + 1, voxel.z()));
            boolean bottom = !solid.contains(BlockPos.asLong(voxel.x(), voxel.y() - 1, voxel.z()));
            boolean side = false;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (solid.contains(BlockPos.asLong(voxel.x() + direction.getStepX(), voxel.y(), voxel.z() + direction.getStepZ()))) {
                    continue;
                }
                side = true;
                float push = range(random, 0.0F, 0.3F);
                x += direction.getStepX() * push;
                z += direction.getStepZ() * push;
                if (random.nextFloat() < SIDE_BULGE_CHANCE) {
                    float out = range(random, 0.45F, 0.7F);
                    blobs.add(new Blob(cell, baseX + direction.getStepX() * out, baseY + range(random, -0.25F, 0.1F),
                            baseZ + direction.getStepZ() * out, range(random, 0.55F, 0.75F)));
                }
            }
            if (bottom) {
                y -= range(random, 0.05F, 0.45F);
                radius += range(random, 0.05F, 0.2F);
                if (random.nextFloat() < HANG_CHANCE) {
                    blobs.add(new Blob(cell, baseX + range(random, -0.3F, 0.3F), baseY - range(random, 0.6F, 0.9F),
                            baseZ + range(random, -0.3F, 0.3F), range(random, 0.55F, 0.8F)));
                }
            }
            if (top) {
                y += range(random, -0.05F, 0.2F);
                if (random.nextFloat() < DOME_CHANCE) {
                    blobs.add(new Blob(cell, baseX + range(random, -0.3F, 0.3F), voxel.y() + 1.0F + range(random, -0.3F, 0.0F),
                            baseZ + range(random, -0.3F, 0.3F), range(random, 0.5F, 0.8F)));
                }
            }
            if (!top && !bottom && !side) {
                x += range(random, -0.1F, 0.1F);
                y += range(random, -0.1F, 0.1F);
                z += range(random, -0.1F, 0.1F);
            }
            blobs.add(new Blob(cell, x, y, z, radius));
        }
        return List.copyOf(blobs);
    }

    static long[] region(List<CloudPuffs.Puff> voxels) {
        Set<Long> cells = new HashSet<>();
        for (CloudPuffs.Puff voxel : voxels) {
            for (int dy = -REGION_REACH; dy <= REGION_REACH; dy++) {
                for (int dz = -REGION_REACH; dz <= REGION_REACH; dz++) {
                    for (int dx = -REGION_REACH; dx <= REGION_REACH; dx++) {
                        cells.add(BlockPos.asLong(voxel.x() + dx, voxel.y() + dy, voxel.z() + dz));
                    }
                }
            }
        }
        return cells.stream().mapToLong(Long::longValue).sorted().toArray();
    }

    static Mesh build(List<Blob> blobs, Set<Long> blocked) {
        List<Blob> active = blobs.stream().filter(blob -> !blocked.contains(blob.cell())).toList();
        if (active.isEmpty()) {
            return Mesh.EMPTY;
        }
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (Blob blob : active) {
            minX = Math.min(minX, blob.x() - blob.radius());
            minY = Math.min(minY, blob.y() - blob.radius());
            minZ = Math.min(minZ, blob.z() - blob.radius());
            maxX = Math.max(maxX, blob.x() + blob.radius());
            maxY = Math.max(maxY, blob.y() + blob.radius());
            maxZ = Math.max(maxZ, blob.z() + blob.radius());
        }
        Grid grid = new Grid(
                Mth.floor(minX / STEP) - PAD, Mth.floor(minY / STEP) - PAD, Mth.floor(minZ / STEP) - PAD,
                Mth.floor(maxX / STEP) + PAD, Mth.floor(maxY / STEP) + PAD, Mth.floor(maxZ / STEP) + PAD);
        for (Blob blob : active) {
            grid.splat(blob);
        }
        grid.blur();
        grid.clampTop();
        grid.captureShape();
        grid.blocked = blocked;
        for (long cell : blocked) {
            grid.block(BlockPos.getX(cell), BlockPos.getY(cell), BlockPos.getZ(cell));
        }
        return new Mesh(grid.surface(SOLID_ISO),
                new Field(grid.originX, grid.originY, grid.originZ, grid.sizeX, grid.sizeY, grid.sizeZ, grid.values));
    }

    private static float range(RandomSource random, float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    private static final class Grid {
        private final int originX;
        private final int originY;
        private final int originZ;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final float[] values;
        private Set<Long> blocked = Set.of();
        private float[] shape;

        Grid(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.originX = minX;
            this.originY = minY;
            this.originZ = minZ;
            this.sizeX = maxX - minX + 1;
            this.sizeY = maxY - minY + 1;
            this.sizeZ = maxZ - minZ + 1;
            this.values = new float[this.sizeX * this.sizeY * this.sizeZ];
        }

        private int index(int i, int j, int k) {
            return (k * this.sizeY + j) * this.sizeX + i;
        }

        private float position(int index, int origin) {
            return (index + origin + 0.5F) * STEP;
        }

        void splat(Blob blob) {
            float radius = blob.radius();
            float radiusSqr = radius * radius;
            int i0 = Math.max(0, Mth.ceil((blob.x() - radius) / STEP - 0.5F) - this.originX);
            int i1 = Math.min(this.sizeX - 1, Mth.floor((blob.x() + radius) / STEP - 0.5F) - this.originX);
            int j0 = Math.max(0, Mth.ceil((blob.y() - radius) / STEP - 0.5F) - this.originY);
            int j1 = Math.min(this.sizeY - 1, Mth.floor((blob.y() + radius) / STEP - 0.5F) - this.originY);
            int k0 = Math.max(0, Mth.ceil((blob.z() - radius) / STEP - 0.5F) - this.originZ);
            int k1 = Math.min(this.sizeZ - 1, Mth.floor((blob.z() + radius) / STEP - 0.5F) - this.originZ);
            for (int k = k0; k <= k1; k++) {
                float dz = this.position(k, this.originZ) - blob.z();
                for (int j = j0; j <= j1; j++) {
                    float dy = this.position(j, this.originY) - blob.y();
                    for (int i = i0; i <= i1; i++) {
                        float dx = this.position(i, this.originX) - blob.x();
                        float falloff = 1.0F - (dx * dx + dy * dy + dz * dz) / radiusSqr;
                        if (falloff > 0.0F) {
                            this.values[this.index(i, j, k)] += falloff * falloff;
                        }
                    }
                }
            }
        }

        void captureShape() {
            this.shape = this.values.clone();
        }

        void blur() {
            float[] scratch = new float[this.values.length];
            int[] strides = {1, this.sizeX, this.sizeX * this.sizeY};
            int[] sizes = {this.sizeX, this.sizeY, this.sizeZ};
            float[] source = this.values;
            float[] target = scratch;
            for (int axis = 0; axis < 3; axis++) {
                int stride = strides[axis];
                for (int k = 0; k < this.sizeZ; k++) {
                    for (int j = 0; j < this.sizeY; j++) {
                        for (int i = 0; i < this.sizeX; i++) {
                            int index = this.index(i, j, k);
                            int along = axis == 0 ? i : axis == 1 ? j : k;
                            float before = along > 0 ? source[index - stride] : 0.0F;
                            float after = along < sizes[axis] - 1 ? source[index + stride] : 0.0F;
                            target[index] = (before + 2.0F * source[index] + after) * 0.25F;
                        }
                    }
                }
                float[] swap = source;
                source = target;
                target = swap;
            }
            System.arraycopy(source, 0, this.values, 0, this.values.length);
        }

        void clampTop() {
            for (int j = 0; j < this.sizeY; j++) {
                float y = this.position(j, this.originY);
                float t = Math.clamp((TOP_LIMIT - y) / TOP_SOFTNESS, 0.0F, 1.0F);
                float scale = t * t * (3.0F - 2.0F * t);
                if (scale >= 1.0F) {
                    continue;
                }
                for (int k = 0; k < this.sizeZ; k++) {
                    for (int i = 0; i < this.sizeX; i++) {
                        this.values[this.index(i, j, k)] *= scale;
                    }
                }
            }
        }

        void block(int cellX, int cellY, int cellZ) {
            for (int dk = 0; dk < PER_BLOCK; dk++) {
                int k = cellZ * PER_BLOCK + dk - this.originZ;
                for (int dj = 0; dj < PER_BLOCK; dj++) {
                    int j = cellY * PER_BLOCK + dj - this.originY;
                    for (int di = 0; di < PER_BLOCK; di++) {
                        int i = cellX * PER_BLOCK + di - this.originX;
                        if (i >= 0 && j >= 0 && k >= 0 && i < this.sizeX && j < this.sizeY && k < this.sizeZ) {
                            this.values[this.index(i, j, k)] = BLOCKED;
                        }
                    }
                }
            }
        }

        float[] surface(float iso) {
            int cellsX = this.sizeX - 1;
            int cellsY = this.sizeY - 1;
            int cellsZ = this.sizeZ - 1;
            int[] vertexOf = new int[cellsX * cellsY * cellsZ];
            Arrays.fill(vertexOf, -1);
            Floats vertices = new Floats();
            float[] corner = new float[8];
            float[] shaped = new float[8];
            float[] normalSource = this.shape != null ? this.shape : this.values;
            float[] point = new float[3];
            for (int k = 0; k < cellsZ; k++) {
                for (int j = 0; j < cellsY; j++) {
                    for (int i = 0; i < cellsX; i++) {
                        int inside = 0;
                        for (int c = 0; c < 8; c++) {
                            int cornerIndex = this.index(i + (c & 1), j + ((c >> 1) & 1), k + ((c >> 2) & 1));
                            corner[c] = this.values[cornerIndex];
                            shaped[c] = normalSource[cornerIndex];
                            if (corner[c] > iso) {
                                inside++;
                            }
                        }
                        if (inside == 0 || inside == 8) {
                            continue;
                        }
                        float sx = 0.0F, sy = 0.0F, sz = 0.0F;
                        int crossings = 0;
                        for (int[] edge : EDGES) {
                            float a = corner[edge[0]];
                            float b = corner[edge[1]];
                            if ((a > iso) == (b > iso)) {
                                continue;
                            }
                            float t = (iso - a) / (b - a);
                            sx += Mth.lerp(t, edge[0] & 1, edge[1] & 1);
                            sy += Mth.lerp(t, (edge[0] >> 1) & 1, (edge[1] >> 1) & 1);
                            sz += Mth.lerp(t, (edge[0] >> 2) & 1, (edge[1] >> 2) & 1);
                            crossings++;
                        }
                        float gx = (shaped[1] - shaped[0]) + (shaped[3] - shaped[2]) + (shaped[5] - shaped[4]) + (shaped[7] - shaped[6]);
                        float gy = (shaped[2] - shaped[0]) + (shaped[3] - shaped[1]) + (shaped[6] - shaped[4]) + (shaped[7] - shaped[5]);
                        float gz = (shaped[4] - shaped[0]) + (shaped[5] - shaped[1]) + (shaped[6] - shaped[2]) + (shaped[7] - shaped[3]);
                        float length = Mth.sqrt(gx * gx + gy * gy + gz * gz);
                        if (length < 1.0E-6F) {
                            gx = 0.0F;
                            gy = -1.0F;
                            gz = 0.0F;
                            length = 1.0F;
                        }
                        point[0] = this.position(i, this.originX) + sx / crossings * STEP;
                        point[1] = this.position(j, this.originY) + sy / crossings * STEP;
                        point[2] = this.position(k, this.originZ) + sz / crossings * STEP;
                        this.pushOut(point);
                        vertexOf[(k * cellsY + j) * cellsX + i] = vertices.size() / VERTEX_STRIDE;
                        vertices.add(point[0]);
                        vertices.add(point[1]);
                        vertices.add(point[2]);
                        vertices.add(-gx / length);
                        vertices.add(-gy / length);
                        vertices.add(-gz / length);
                    }
                }
            }
            Floats quads = new Floats();
            float[] cellVertices = vertices.toArray();
            for (int k = 0; k < this.sizeZ; k++) {
                for (int j = 0; j < this.sizeY; j++) {
                    for (int i = 0; i < this.sizeX; i++) {
                        boolean here = this.values[this.index(i, j, k)] > iso;
                        if (i + 1 < this.sizeX && j > 0 && k > 0 && j <= cellsY && k <= cellsZ && i < cellsX
                                && here != this.values[this.index(i + 1, j, k)] > iso) {
                            quad(quads, cellVertices, vertexOf, cellsX, cellsY,
                                    i, j - 1, k - 1, i, j, k - 1, i, j, k, i, j - 1, k);
                        }
                        if (j + 1 < this.sizeY && i > 0 && k > 0 && i <= cellsX && k <= cellsZ && j < cellsY
                                && here != this.values[this.index(i, j + 1, k)] > iso) {
                            quad(quads, cellVertices, vertexOf, cellsX, cellsY,
                                    i - 1, j, k - 1, i, j, k - 1, i, j, k, i - 1, j, k);
                        }
                        if (k + 1 < this.sizeZ && i > 0 && j > 0 && i <= cellsX && j <= cellsY && k < cellsZ
                                && here != this.values[this.index(i, j, k + 1)] > iso) {
                            quad(quads, cellVertices, vertexOf, cellsX, cellsY,
                                    i - 1, j - 1, k, i, j - 1, k, i, j, k, i - 1, j, k);
                        }
                    }
                }
            }
            return quads.toArray();
        }

        private void pushOut(float[] point) {
            for (int attempt = 0; attempt < 3; attempt++) {
                int cellX = Mth.floor(point[0]);
                int cellY = Mth.floor(point[1]);
                int cellZ = Mth.floor(point[2]);
                if (!this.blocked.contains(BlockPos.asLong(cellX, cellY, cellZ))) {
                    return;
                }
                int[] cell = {cellX, cellY, cellZ};
                int axis = 0;
                float best = Float.MAX_VALUE;
                float target = 0.0F;
                for (int a = 0; a < 3; a++) {
                    float low = point[a] - cell[a];
                    float high = cell[a] + 1 - point[a];
                    if (low < best) {
                        best = low;
                        axis = a;
                        target = cell[a] - PUSH_MARGIN;
                    }
                    if (high < best) {
                        best = high;
                        axis = a;
                        target = cell[a] + 1 + PUSH_MARGIN;
                    }
                }
                point[axis] = target;
            }
        }

        private static boolean facesOutward(float[] vertices, int[] ids) {
            int a = ids[0] * VERTEX_STRIDE;
            int b = ids[1] * VERTEX_STRIDE;
            int c = ids[2] * VERTEX_STRIDE;
            int d = ids[3] * VERTEX_STRIDE;
            float ex = vertices[c] - vertices[a];
            float ey = vertices[c + 1] - vertices[a + 1];
            float ez = vertices[c + 2] - vertices[a + 2];
            float fx = vertices[d] - vertices[b];
            float fy = vertices[d + 1] - vertices[b + 1];
            float fz = vertices[d + 2] - vertices[b + 2];
            float nx = ey * fz - ez * fy;
            float ny = ez * fx - ex * fz;
            float nz = ex * fy - ey * fx;
            float sx = 0.0F, sy = 0.0F, sz = 0.0F;
            for (int id : ids) {
                sx += vertices[id * VERTEX_STRIDE + 3];
                sy += vertices[id * VERTEX_STRIDE + 4];
                sz += vertices[id * VERTEX_STRIDE + 5];
            }
            return nx * sx + ny * sy + nz * sz >= 0.0F;
        }

        private static void quad(Floats quads, float[] cellVertices, int[] vertexOf, int cellsX, int cellsY, int... cells) {
            int[] ids = new int[4];
            for (int n = 0; n < 4; n++) {
                int i = cells[n * 3];
                int j = cells[n * 3 + 1];
                int k = cells[n * 3 + 2];
                ids[n] = vertexOf[(k * cellsY + j) * cellsX + i];
                if (ids[n] < 0) {
                    return;
                }
            }
            if (!facesOutward(cellVertices, ids)) {
                int swap = ids[1];
                ids[1] = ids[3];
                ids[3] = swap;
            }
            for (int id : ids) {
                for (int f = 0; f < VERTEX_STRIDE; f++) {
                    quads.add(cellVertices[id * VERTEX_STRIDE + f]);
                }
            }
        }
    }

    private static final class Floats {
        private float[] data = new float[1024];
        private int size;

        void add(float value) {
            if (this.size == this.data.length) {
                this.data = Arrays.copyOf(this.data, this.size * 2);
            }
            this.data[this.size++] = value;
        }

        int size() {
            return this.size;
        }

        float[] toArray() {
            return Arrays.copyOf(this.data, this.size);
        }
    }
}
