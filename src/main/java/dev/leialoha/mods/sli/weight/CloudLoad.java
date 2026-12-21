package dev.leialoha.mods.sli.weight;

import java.util.List;

public final class CloudLoad {
    private CloudLoad() {
    }

    public static int sinkCount(List<Integer> bottomUpWeights, int capacity) {
        int total = 0;
        for (int weight : bottomUpWeights) {
            total += weight;
        }
        int sinking = 0;
        while (total > capacity && sinking < bottomUpWeights.size()) {
            total -= bottomUpWeights.get(sinking++);
        }
        return sinking;
    }
}
