package dev.leialoha.mods.sli.web;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public final class WebView {
    private static final Map<UUID, CloudModelPayload> MODELS = new HashMap<>();
    private static List<Strand> strands = List.of();

    private WebView() {
    }

    static void show(WebPayload payload) {
        strands = List.copyOf(payload.strands());
    }

    static void keep(CloudModelPayload payload) {
        MODELS.put(payload.owner(), payload);
    }

    public static List<Strand> strands() {
        return strands;
    }

    public static @Nullable CloudModelPayload model(UUID owner) {
        return MODELS.get(owner);
    }

    public static void clear() {
        strands = List.of();
        MODELS.clear();
    }
}
