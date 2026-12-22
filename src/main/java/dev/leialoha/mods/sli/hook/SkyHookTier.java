package dev.leialoha.mods.sli.hook;

public enum SkyHookTier {
    COPPER(0, 12),
    IRON(1, 20),
    DIAMOND(2, 32);

    private final int links;
    private final int span;

    SkyHookTier(int links, int span) {
        this.links = links;
        this.span = span;
    }

    public int links() {
        return this.links;
    }

    public int span() {
        return this.span;
    }
}
