package dev.leialoha.mods.sli.compat;

import net.neoforged.fml.ModList;

public final class SliFeatures {
    public static final String IRIS_ID = "iris";
    public static final String CURIOS_ID = "curios";

    private static Boolean iris;
    private static Boolean curios;

    private SliFeatures() {
    }

    public static boolean iris() {
        if (iris == null) {
            iris = ModList.get().isLoaded(IRIS_ID);
        }
        return iris;
    }

    public static boolean curios() {
        if (curios == null) {
            curios = ModList.get().isLoaded(CURIOS_ID);
        }
        return curios;
    }
}
