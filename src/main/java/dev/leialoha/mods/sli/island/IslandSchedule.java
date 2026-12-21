package dev.leialoha.mods.sli.island;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;

public final class IslandSchedule {
    public static final int TARGET_TICKS = 40;
    public static final int MAX_PER_TICK = 64;

    private IslandSchedule() {
    }

    public static int duration(int total) {
        return Math.max(TARGET_TICKS, Math.ceilDiv(total, MAX_PER_TICK));
    }

    public static int doneBy(int total, int tick) {
        int duration = duration(total);
        if (tick >= duration) {
            return total;
        }
        return tick <= 0 ? 0 : (int) ((long) total * tick / duration);
    }

    public static <T> List<T> breakOrder(List<T> items, Random random) {
        List<T> order = new ArrayList<>(items);
        Collections.shuffle(order, random);
        return order;
    }

    public static <T> List<T> buildOrder(List<T> items, ToIntFunction<T> height, Random random) {
        List<T> order = breakOrder(items, random);
        order.sort(Comparator.comparingInt(height));
        return order;
    }
}
