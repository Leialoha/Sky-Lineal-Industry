package dev.leialoha.mods.sli.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CloudMesherTest {
    private static final float PENETRATION = 0.02F;
    private static final CloudLayout LAYOUT = CloudLayout.generate(12345L, UUID.fromString("5f1c3a2e-8b7d-4e21-9c4f-0a1b2c3d4e5f"));

    private static List<CloudMesher.Blob> blobs() {
        List<CloudPuffs.Puff> voxels = CloudPuffs.generate(LAYOUT);
        return CloudMesher.blobs(voxels, CloudPuffs.seed(LAYOUT.cells()));
    }

    @Test
    void producesFiniteUnitNormalSurface() {
        CloudMesher.Mesh mesh = CloudMesher.build(blobs(), Set.of());
        float[] solid = mesh.solid();
        assertTrue(solid.length > 0, "empty solid surface");
        assertTrue(solid.length % (4 * CloudMesher.VERTEX_STRIDE) == 0, "vertices are not whole quads");
        for (int v = 0; v < solid.length; v += CloudMesher.VERTEX_STRIDE) {
            for (int f = 0; f < CloudMesher.VERTEX_STRIDE; f++) {
                assertTrue(Float.isFinite(solid[v + f]), "non-finite vertex data");
            }
            float length = solid[v + 3] * solid[v + 3] + solid[v + 4] * solid[v + 4] + solid[v + 5] * solid[v + 5];
            assertTrue(Math.abs(length - 1.0F) < 1.0E-3F, "normal is not unit length");
            assertTrue(solid[v + 1] <= 0.65F, "solid surface rises too far above the walkable top: " + solid[v + 1]);
        }
    }

    @Test
    void stayOutOfBlockedCells() {
        BlockPos cell = new BlockPos(0, -1, 0);
        CloudMesher.Mesh mesh = CloudMesher.build(blobs(), Set.of(cell.asLong()));
        float[] surface = mesh.solid();
        for (int v = 0; v < surface.length; v += CloudMesher.VERTEX_STRIDE) {
            boolean inside = surface[v] > cell.getX() + PENETRATION && surface[v] < cell.getX() + 1.0F - PENETRATION
                    && surface[v + 1] > cell.getY() + PENETRATION && surface[v + 1] < cell.getY() + 1.0F - PENETRATION
                    && surface[v + 2] > cell.getZ() + PENETRATION && surface[v + 2] < cell.getZ() + 1.0F - PENETRATION;
            assertFalse(inside, "surface vertex inside a blocked cell at " + surface[v] + ", " + surface[v + 1] + ", " + surface[v + 2]);
        }
    }

    @Test
    void densityIsSolidInsideAndEmptyFarAway() {
        CloudMesher.Mesh mesh = CloudMesher.build(blobs(), Set.of());
        assertTrue(mesh.density(1.0F, -1.0F, 1.0F) > CloudMesher.SOLID_ISO, "core of the cloud is not solid");
        assertTrue(mesh.density(1.0F, 30.0F, 1.0F) == 0.0F, "density far above the cloud is not zero");
    }

    @Test
    void surfaceAroundPlacedBlockFacesUp() {
        BlockPos block = new BlockPos(1, 0, 1);
        CloudMesher.Mesh mesh = CloudMesher.build(blobs(), Set.of(block.asLong()));
        float[] solid = mesh.solid();
        float sum = 0.0F;
        int count = 0;
        for (int v = 0; v < solid.length; v += CloudMesher.VERTEX_STRIDE) {
            float x = solid[v];
            float y = solid[v + 1];
            float z = solid[v + 2];
            boolean ring = x > block.getX() - 0.5F && x < block.getX() + 1.5F && z > block.getZ() - 0.5F && z < block.getZ() + 1.5F
                    && !(x > block.getX() && x < block.getX() + 1.0F && z > block.getZ() && z < block.getZ() + 1.0F)
                    && y > -0.2F;
            if (ring) {
                sum += solid[v + 4];
                count++;
            }
        }
        int sideways = 0;
        StringBuilder sample = new StringBuilder();
        for (int v = 0; v < solid.length; v += CloudMesher.VERTEX_STRIDE) {
            float x = solid[v];
            float y = solid[v + 1];
            float z = solid[v + 2];
            if (x > block.getX() - 0.5F && x < block.getX() + 1.5F && z > block.getZ() - 0.5F && z < block.getZ() + 1.5F
                    && !(x > block.getX() && x < block.getX() + 1.0F && z > block.getZ() && z < block.getZ() + 1.0F) && y > -0.2F) {
                if (solid[v + 4] < 0.35F) {
                    sideways++;
                    if (sample.length() < 400) {
                        sample.append(String.format("(%.2f %.2f %.2f n=%.2f %.2f %.2f) ", x, y, z, solid[v + 3], solid[v + 4], solid[v + 5]));
                    }
                }
            }
        }
        assertTrue(count > 0, "no surface around the placed block");
        assertTrue(sideways == 0, sideways + " vertices around the placed block face sideways: " + sample);
    }

    @Test
    void quadsWindTowardTheirNormals() {
        float[] solid = CloudMesher.build(blobs(), Set.of()).solid();
        int stride = CloudMesher.VERTEX_STRIDE;
        for (int q = 0; q < solid.length; q += 4 * stride) {
            float ex = solid[q + 2 * stride] - solid[q];
            float ey = solid[q + 2 * stride + 1] - solid[q + 1];
            float ez = solid[q + 2 * stride + 2] - solid[q + 2];
            float fx = solid[q + 3 * stride] - solid[q + stride];
            float fy = solid[q + 3 * stride + 1] - solid[q + stride + 1];
            float fz = solid[q + 3 * stride + 2] - solid[q + stride + 2];
            float nx = ey * fz - ez * fy;
            float ny = ez * fx - ex * fz;
            float nz = ex * fy - ey * fx;
            float dot = 0.0F;
            for (int v = 0; v < 4; v++) {
                int base = q + v * stride;
                dot += nx * solid[base + 3] + ny * solid[base + 4] + nz * solid[base + 5];
            }
            assertTrue(dot >= 0.0F, "quad at " + solid[q] + ", " + solid[q + 1] + ", " + solid[q + 2] + " winds away from its normals");
        }
    }

    @Test
    void rebuildsQuickly() {
        List<CloudMesher.Blob> blobs = blobs();
        CloudVolume.encode(CloudMesher.build(blobs, Set.of()).field(), Set.of());
        long start = System.nanoTime();
        int runs = 10;
        CloudMesher.Mesh mesh = null;
        for (int i = 0; i < runs; i++) {
            mesh = CloudMesher.build(blobs, Set.of());
            CloudVolume.encode(mesh.field(), Set.of());
        }
        long millis = (System.nanoTime() - start) / 1_000_000 / runs;
        System.out.println("cloud rebuild with volume encode: " + millis + " ms, quads=" + mesh.solid().length / 24
                + ", field=" + mesh.field().sizeX() + "x" + mesh.field().sizeY() + "x" + mesh.field().sizeZ());
        assertTrue(millis < 50, "cloud rebuild took " + millis + " ms");
    }
}
