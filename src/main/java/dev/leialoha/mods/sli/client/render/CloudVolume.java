package dev.leialoha.mods.sli.client.render;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

final class CloudVolume {
    static final int HEADER_PIXELS = 6;
    static final float MAX_DENSITY = 2.0F;
    static final float OCCUPIED = 0.05F;
    static final int ORIGIN_BIAS = 32768;
    private static final int BYTE = 255;
    private static final int PER_BLOCK = 3;

    private CloudVolume() {
    }

    static Encoded encode(CloudMesher.Field field, Set<Long> blocked) {
        int sizeX = field.sizeX();
        int sizeY = field.sizeY();
        int sizeZ = field.sizeZ();
        int width = Math.max(sizeX, HEADER_PIXELS);
        int height = 1 + sizeY * sizeZ;
        int[] pixels = new int[width * height];
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        float[] values = field.values();
        for (int k = 0; k < sizeZ; k++) {
            for (int j = 0; j < sizeY; j++) {
                for (int i = 0; i < sizeX; i++) {
                    float value = values[(k * sizeY + j) * sizeX + i];
                    boolean solid = blocked.contains(BlockPos.asLong(
                            Math.floorDiv(i + field.originX(), PER_BLOCK),
                            Math.floorDiv(j + field.originY(), PER_BLOCK),
                            Math.floorDiv(k + field.originZ(), PER_BLOCK)));
                    int density = solid ? 0 : quantize(value);
                    pixels[row(j, k, sizeZ) * width + i] = abgr(density, solid ? BYTE : 0, 0, BYTE);
                    if (density > 0 && value > OCCUPIED) {
                        minX = Math.min(minX, i);
                        minY = Math.min(minY, j);
                        minZ = Math.min(minZ, k);
                        maxX = Math.max(maxX, i);
                        maxY = Math.max(maxY, j);
                        maxZ = Math.max(maxZ, k);
                    }
                }
            }
        }
        if (minX > maxX) {
            return new Encoded(width, height, pixels, false, field.originX(), field.originY(), field.originZ(), 0, 0, 0, 0, 0, 0);
        }
        minX = Math.max(0, minX - 1);
        minY = Math.max(0, minY - 1);
        minZ = Math.max(0, minZ - 1);
        maxX = Math.min(sizeX - 1, maxX + 1);
        maxY = Math.min(sizeY - 1, maxY + 1);
        maxZ = Math.min(sizeZ - 1, maxZ + 1);
        pixels[0] = words(sizeX, sizeY);
        pixels[1] = words(sizeZ, field.originX() + ORIGIN_BIAS);
        pixels[2] = words(field.originY() + ORIGIN_BIAS, field.originZ() + ORIGIN_BIAS);
        pixels[3] = words(minX, minY);
        pixels[4] = words(minZ, maxX);
        pixels[5] = words(maxY, maxZ);
        return new Encoded(width, height, pixels, true, field.originX(), field.originY(), field.originZ(), minX, minY, minZ, maxX, maxY, maxZ);
    }

    static int row(int j, int k, int sizeZ) {
        return 1 + j * sizeZ + k;
    }

    static int quantize(float value) {
        return Math.round(Mth.clamp(value, 0.0F, MAX_DENSITY) / MAX_DENSITY * BYTE);
    }

    static int abgr(int red, int green, int blue, int alpha) {
        return (alpha & BYTE) << 24 | (blue & BYTE) << 16 | (green & BYTE) << 8 | red & BYTE;
    }

    private static int words(int low, int high) {
        return abgr(low & BYTE, low >>> 8 & BYTE, high & BYTE, high >>> 8 & BYTE);
    }

    record Encoded(int width, int height, int[] pixels, boolean occupied,
            int originX, int originY, int originZ,
            int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        float boxMinX() {
            return (this.minX + this.originX + 0.5F) / PER_BLOCK;
        }

        float boxMinY() {
            return (this.minY + this.originY + 0.5F) / PER_BLOCK;
        }

        float boxMinZ() {
            return (this.minZ + this.originZ + 0.5F) / PER_BLOCK;
        }

        float boxMaxX() {
            return (this.maxX + this.originX + 0.5F) / PER_BLOCK;
        }

        float boxMaxY() {
            return (this.maxY + this.originY + 0.5F) / PER_BLOCK;
        }

        float boxMaxZ() {
            return (this.maxZ + this.originZ + 0.5F) / PER_BLOCK;
        }
    }
}
