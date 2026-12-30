package dev.leialoha.mods.sli.weight;

import net.minecraft.util.Mth;

final class Debris {
    static final int MAX_DAMAGE = 40;
    private static final float WEIGHT_PER_DAMAGE = 4.0F;

    private Debris() {
    }

    static float perBlock(int weight) {
        return weight / WEIGHT_PER_DAMAGE;
    }

    static int damage(double fallen, int weight) {
        return Math.clamp(Mth.floor(Mth.ceil(fallen - 1.0) * perBlock(weight)), 0, MAX_DAMAGE);
    }
}
