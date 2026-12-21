package dev.leialoha.mods.sli.compat;

import net.neoforged.fml.ModList;

public final class SliFeatures {
    public static final String IRIS_ID = "iris";

    private static Boolean iris;

    private SliFeatures() {
    }

    public static boolean iris() {
        if (iris == null) {
            iris = ModList.get().isLoaded(IRIS_ID);
        }
        return iris;
    }
}
