package dev.leialoha.mods.sli.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.leialoha.mods.sli.platform.CloudLayout;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CloudVolumeTest {
    private static final CloudLayout LAYOUT = CloudLayout.generate(12345L, UUID.fromString("5f1c3a2e-8b7d-4e21-9c4f-0a1b2c3d4e5f"));
    private static final float STEP = CloudVolume.MAX_DENSITY / 255.0F;

    private static CloudMesher.Field field(Set<Long> blocked) {
        List<CloudPuffs.Puff> voxels = CloudPuffs.generate(LAYOUT);
        return CloudMesher.build(CloudMesher.blobs(voxels, CloudPuffs.seed(LAYOUT.cells())), blocked).field();
    }

    private static int red(int abgr) {
        return abgr & 0xFF;
    }

    private static int green(int abgr) {
        return abgr >>> 8 & 0xFF;
    }

    private static int lowWord(int abgr) {
        return (abgr & 0xFF) | (abgr >>> 8 & 0xFF) << 8;
    }

    private static int highWord(int abgr) {
        return (abgr >>> 16 & 0xFF) | (abgr >>> 24 & 0xFF) << 8;
    }

    @Test
    void densityRoundTripsWithinOneStep() {
        CloudMesher.Field field = field(Set.of());
        CloudVolume.Encoded encoded = CloudVolume.encode(field, Set.of());
        assertTrue(encoded.occupied(), "volume reported empty");
        float[] values = field.values();
        for (int k = 0; k < field.sizeZ(); k++) {
            for (int j = 0; j < field.sizeY(); j++) {
                for (int i = 0; i < field.sizeX(); i++) {
                    float expected = Math.clamp(values[(k * field.sizeY() + j) * field.sizeX() + i], 0.0F, CloudVolume.MAX_DENSITY);
                    int pixel = encoded.pixels()[CloudVolume.row(j, k, field.sizeZ()) * encoded.width() + i];
                    float decoded = red(pixel) * STEP;
                    assertTrue(Math.abs(decoded - expected) <= STEP, "sample " + i + "," + j + "," + k + " decoded " + decoded + " for " + expected);
                    assertEquals(0, green(pixel), "unblocked sample marked blocked");
                }
            }
        }
    }

    @Test
    void headerDescribesTheGrid() {
        CloudMesher.Field field = field(Set.of());
        CloudVolume.Encoded encoded = CloudVolume.encode(field, Set.of());
        int[] pixels = encoded.pixels();
        assertEquals(field.sizeX(), lowWord(pixels[0]));
        assertEquals(field.sizeY(), highWord(pixels[0]));
        assertEquals(field.sizeZ(), lowWord(pixels[1]));
        assertEquals(field.originX(), highWord(pixels[1]) - CloudVolume.ORIGIN_BIAS);
        assertEquals(field.originY(), lowWord(pixels[2]) - CloudVolume.ORIGIN_BIAS);
        assertEquals(field.originZ(), highWord(pixels[2]) - CloudVolume.ORIGIN_BIAS);
        assertEquals(encoded.minX(), lowWord(pixels[3]));
        assertEquals(encoded.minY(), highWord(pixels[3]));
        assertEquals(encoded.minZ(), lowWord(pixels[4]));
        assertEquals(encoded.maxX(), highWord(pixels[4]));
        assertEquals(encoded.maxY(), lowWord(pixels[5]));
        assertEquals(encoded.maxZ(), highWord(pixels[5]));
        assertEquals(1 + field.sizeY() * field.sizeZ(), encoded.height());
        assertTrue(encoded.boxMaxY() <= 1.0F, "volume box rises far above the walkable top: " + encoded.boxMaxY());
    }

    @Test
    void blockedCellsReadEmptyAndMarked() {
        BlockPos cell = new BlockPos(0, -1, 0);
        Set<Long> blocked = Set.of(cell.asLong());
        CloudMesher.Field field = field(blocked);
        CloudVolume.Encoded encoded = CloudVolume.encode(field, blocked);
        int marked = 0;
        for (int k = 0; k < field.sizeZ(); k++) {
            for (int j = 0; j < field.sizeY(); j++) {
                for (int i = 0; i < field.sizeX(); i++) {
                    boolean inCell = Math.floorDiv(i + field.originX(), 3) == cell.getX()
                            && Math.floorDiv(j + field.originY(), 3) == cell.getY()
                            && Math.floorDiv(k + field.originZ(), 3) == cell.getZ();
                    int pixel = encoded.pixels()[CloudVolume.row(j, k, field.sizeZ()) * encoded.width() + i];
                    if (inCell) {
                        marked++;
                        assertEquals(0, red(pixel), "blocked sample has density");
                        assertEquals(255, green(pixel), "blocked sample not marked");
                    } else {
                        assertEquals(0, green(pixel), "sample outside the blocked cell marked");
                    }
                }
            }
        }
        assertEquals(27, marked, "a blocked cell should cover 3x3x3 samples");
    }
}
