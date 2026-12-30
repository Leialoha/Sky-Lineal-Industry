package dev.leialoha.mods.sli.weight;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.leialoha.mods.sli.weight.LoadPaths.Link;
import org.junit.jupiter.api.Test;

class LoadPathsTest {
    private static final int GROUND = LoadPaths.GROUND;

    private static LoadPaths beam(int strength, int reach, int... weights) {
        LoadPaths paths = new LoadPaths();
        for (int weight : weights) {
            paths.add(weight);
        }
        paths.link(0, GROUND, Link.SIDE, strength, reach);
        for (int i = 1; i < weights.length; i++) {
            paths.link(i, i - 1, Link.SIDE, strength, reach);
            paths.link(i - 1, i, Link.SIDE, strength, reach);
        }
        return paths;
    }

    @Test
    void reachIsCountedFromTheSupport() {
        LoadPaths paths = beam(32, 3, 1, 1, 1, 1);
        assertTrue(paths.held(2));
        assertFalse(paths.held(3));
    }

    @Test
    void blocksThatOnlyHoldEachOtherAreNotHeld() {
        LoadPaths paths = new LoadPaths();
        int lower = paths.add(1);
        int upper = paths.add(1);
        paths.link(upper, lower, Link.REST, LoadPaths.UNBREAKABLE, 0);
        paths.link(lower, upper, Link.HANG, 32, 4);
        assertFalse(paths.held(lower));
        assertFalse(paths.held(upper));
    }

    @Test
    void aRiderDoesNotExtendTheReachOfItsOwnSupport() {
        LoadPaths paths = beam(32, 3, 1, 1, 1, 1);
        int rider = paths.add(1);
        paths.link(rider, 2, Link.REST, LoadPaths.UNBREAKABLE, 0);
        paths.link(2, rider, Link.HANG, 32, 4);
        assertTrue(paths.held(rider));
        assertFalse(paths.held(3));
    }

    @Test
    void onlyThePartPastTheWeakLinkFails() {
        LoadPaths thickRoot = beam(32, 3, 3, 3, 43);
        thickRoot.link(1, GROUND, Link.SIDE, 32, 3);
        LoadPaths.Overload tip = thickRoot.overload();
        assertArrayEquals(new boolean[] {false, false, true}, tip.failing());
        assertArrayEquals(new boolean[] {false, false, true}, tip.weak());
        LoadPaths.Overload root = beam(32, 3, 3, 3, 30).overload();
        assertArrayEquals(new boolean[] {true, true, true}, root.failing());
        assertArrayEquals(new boolean[] {true, false, false}, root.weak());
        assertFalse(beam(32, 3, 3, 3, 26).overload().any());
    }

    @Test
    void aSecondSupportSharesTheLoad() {
        LoadPaths paths = beam(32, 3, 30, 30);
        assertTrue(paths.overload().any());
        LoadPaths shared = beam(32, 3, 30, 30);
        shared.link(1, GROUND, Link.SIDE, 32, 3);
        assertFalse(shared.overload().any());
    }

    @Test
    void chainsRestartTheReachAndHaveTheirOwnLength() {
        LoadPaths paths = beam(200, 3, 1, 1, 1);
        int chain = paths.add(1);
        paths.link(chain, 2, Link.CHAIN_TOP, 128, 16);
        for (int i = 1; i < 17; i++) {
            int next = paths.add(1);
            paths.link(next, chain, Link.HANG, 128, 16);
            chain = next;
        }
        int hung = paths.add(1);
        paths.link(hung, chain - 1, Link.CHAIN_END, 128, 0);
        int beside = paths.add(1);
        paths.link(beside, hung, Link.SIDE, 32, 1);
        assertTrue(paths.held(chain - 1));
        assertFalse(paths.held(chain));
        assertTrue(paths.held(beside));
    }

    @Test
    void nothingHangsFromABracket() {
        LoadPaths paths = new LoadPaths();
        int bracket = paths.add(1);
        int next = paths.add(1);
        int rider = paths.add(1);
        paths.link(bracket, GROUND, Link.BACK, 32, 0);
        paths.link(next, bracket, Link.BACK, 32, 0);
        paths.link(rider, bracket, Link.REST, LoadPaths.UNBREAKABLE, 0);
        assertTrue(paths.held(bracket));
        assertFalse(paths.held(next));
        assertTrue(paths.held(rider));
    }

    @Test
    void stressRisesWithTheLoad() {
        assertEquals(0, beam(100, 3, 10).stress(5)[0]);
        assertEquals(2, beam(100, 3, 50).stress(5)[0]);
        assertEquals(5, beam(100, 3, 101).stress(5)[0]);
    }

    @Test
    void solvesALargePlatformQuickly() {
        long best = Long.MAX_VALUE;
        for (int run = 0; run < 40; run++) {
            LoadPaths paths = grid(64);
            long start = System.nanoTime();
            assertFalse(paths.overload().any());
            best = Math.min(best, System.nanoTime() - start);
        }
        assertTrue(best < 5_000_000L, "4096 blocks took " + best / 1000 + " us");
    }

    private static LoadPaths grid(int size) {
        LoadPaths paths = new LoadPaths();
        for (int i = 0; i < size * size; i++) {
            paths.add(3);
        }
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                if (x % 4 == 0 && z % 4 == 0) {
                    paths.link(z * size + x, GROUND, Link.REST, LoadPaths.UNBREAKABLE, 0);
                }
                for (int[] side : sides) {
                    int nx = x + side[0];
                    int nz = z + side[1];
                    if (nx >= 0 && nz >= 0 && nx < size && nz < size) {
                        paths.link(z * size + x, nz * size + nx, Link.SIDE, 64, 6);
                    }
                }
            }
        }
        return paths;
    }
}
