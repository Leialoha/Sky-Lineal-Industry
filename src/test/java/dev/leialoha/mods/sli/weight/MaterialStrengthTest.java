package dev.leialoha.mods.sli.weight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.leialoha.mods.sli.SliServerConfig;
import org.junit.jupiter.api.Test;

class MaterialStrengthTest {
    @Test
    void theWeakerMaterialDecides() {
        assertEquals(32, OverhangKind.joint(OverhangKind.PLANKS, false, OverhangKind.FOUNDATION, false));
        assertEquals(32, OverhangKind.joint(OverhangKind.FOUNDATION, false, OverhangKind.PLANKS, false));
        assertEquals(36, OverhangKind.joint(OverhangKind.METAL, false, OverhangKind.FOUNDATION, false));
        assertEquals(2, OverhangKind.joint(OverhangKind.METAL, false, OverhangKind.DIRT, false));
    }

    @Test
    void logsAreStrongestAlongTheGrain() {
        assertEquals(48, OverhangKind.joint(OverhangKind.LOG, true, OverhangKind.LOG, true));
        assertEquals(32, OverhangKind.joint(OverhangKind.LOG, true, OverhangKind.LOG, false));
    }

    @Test
    void nothingReachesPastTheCap() {
        LoadPaths paths = new LoadPaths();
        int cap = SliServerConfig.DEFAULT_MAX_REACH;
        for (int i = 0; i <= cap; i++) {
            paths.add(1);
            paths.link(i, i - 1, LoadPaths.Link.SIDE, 4096, cap);
        }
        assertTrue(paths.held(cap - 1));
        assertFalse(paths.held(cap));
    }

    @Test
    void debrisDamageGrowsWithHeightAndWeight() {
        assertEquals(0, Debris.damage(1.0, 3));
        assertEquals(0, Debris.damage(0.0, 20));
        assertEquals(6, Debris.damage(9.0, 3));
        assertEquals(24, Debris.damage(9.0, 12));
        assertEquals(40, Debris.damage(100.0, 20));
    }
}
