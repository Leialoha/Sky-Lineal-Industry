package dev.leialoha.mods.sli.weight;

final class Debris {
    static final int MAX_DAMAGE = 40;
    private static final float WEIGHT_PER_DAMAGE = 4.0F;

    private Debris() {
    }

    static float perBlock(int weight) {
        return weight / WEIGHT_PER_DAMAGE;
    }
}
