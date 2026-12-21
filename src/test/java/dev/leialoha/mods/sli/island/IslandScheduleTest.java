package dev.leialoha.mods.sli.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class IslandScheduleTest {
    @Test
    void neverExceedsTheTickBudget() {
        for (int total = 1; total <= IslandCapture.MAX_BLOCKS; total++) {
            int duration = IslandSchedule.duration(total);
            int previous = 0;
            for (int tick = 1; tick <= duration; tick++) {
                int done = IslandSchedule.doneBy(total, tick);
                int step = done - previous;
                assertTrue(step >= 0 && step <= IslandSchedule.MAX_PER_TICK, "total " + total + " tick " + tick + " step " + step);
                previous = done;
            }
            assertEquals(total, previous, "total " + total + " did not finish");
        }
    }

    @Test
    void smallIslandsStillTakeAboutTwoSeconds() {
        for (int total = 1; total <= 40; total++) {
            int lastTick = 0;
            for (int tick = 1; tick <= IslandSchedule.duration(total); tick++) {
                if (IslandSchedule.doneBy(total, tick) == total) {
                    lastTick = tick;
                    break;
                }
            }
            assertTrue(lastTick >= 30, "total " + total + " finished on tick " + lastTick);
        }
        assertTrue(IslandSchedule.duration(IslandCapture.MAX_BLOCKS) <= 70, "the largest island takes too long");
    }

    @Test
    void buildsBottomToTopInRandomOrderWithinLayers() {
        List<int[]> blocks = new ArrayList<>();
        for (int y = 0; y < 4; y++) {
            for (int i = 0; i < 25; i++) {
                blocks.add(new int[]{i, y});
            }
        }
        List<int[]> first = IslandSchedule.buildOrder(blocks, block -> block[1], new Random(1));
        List<int[]> second = IslandSchedule.buildOrder(blocks, block -> block[1], new Random(2));
        assertEquals(new HashSet<>(blocks), new HashSet<>(first));
        for (int i = 1; i < first.size(); i++) {
            assertTrue(first.get(i - 1)[1] <= first.get(i)[1], "a higher block came before a lower one at " + i);
        }
        assertTrue(!first.equals(second), "two seeds produced the same order");
        assertTrue(!first.subList(0, 25).equals(blocks.subList(0, 25)), "the bottom layer kept its input order");
    }

    @Test
    void breakOrderIsAShuffledPermutation() {
        List<Integer> blocks = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            blocks.add(i);
        }
        List<Integer> order = IslandSchedule.breakOrder(blocks, new Random(3));
        assertEquals(new HashSet<>(blocks), new HashSet<>(order));
        assertTrue(!order.equals(blocks), "break order was not shuffled");
    }
}
