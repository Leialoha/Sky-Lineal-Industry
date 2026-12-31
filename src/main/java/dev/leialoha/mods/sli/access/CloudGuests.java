package dev.leialoha.mods.sli.access;

import com.mojang.serialization.Codec;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class CloudGuests extends SavedData {
    public static final int MAX_GUESTS = 64;
    public static final Codec<CloudGuests> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Guest.CODEC.listOf())
            .xmap(CloudGuests::new, CloudGuests::lists);
    private static final SavedDataType<CloudGuests> TYPE = new SavedDataType<>(SkyLinealIndustry.id("cloud_guests"), CloudGuests::new, CODEC);

    private final Map<UUID, Map<UUID, Guest>> guests = new HashMap<>();

    public CloudGuests() {
    }

    private CloudGuests(Map<UUID, List<Guest>> lists) {
        lists.forEach((owner, list) -> list.forEach(guest -> this.of(owner).put(guest.id(), guest)));
    }

    public static CloudGuests get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    private Map<UUID, Guest> of(UUID owner) {
        return this.guests.computeIfAbsent(owner, key -> new LinkedHashMap<>());
    }

    private Map<UUID, List<Guest>> lists() {
        Map<UUID, List<Guest>> lists = new HashMap<>();
        this.guests.forEach((owner, list) -> {
            if (!list.isEmpty()) {
                lists.put(owner, List.copyOf(list.values()));
            }
        });
        return lists;
    }

    public List<Guest> list(UUID owner) {
        List<Guest> list = new ArrayList<>(this.guests.getOrDefault(owner, Map.of()).values());
        list.sort(Comparator.comparing(Guest::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    Access put(UUID owner, Guest guest) {
        Guest before = guest.access() == Access.NONE ? this.of(owner).remove(guest.id()) : this.of(owner).put(guest.id(), guest);
        this.setDirty();
        return before == null ? Access.NONE : before.access();
    }

    public Access access(UUID owner, UUID guest) {
        Guest found = this.guests.getOrDefault(owner, Map.of()).get(guest);
        return found == null ? Access.NONE : found.access();
    }

    public CloudGuard guard(UUID owner) {
        Map<UUID, Access> allowed = new HashMap<>();
        this.guests.getOrDefault(owner, Map.of()).forEach((id, guest) -> allowed.put(id, guest.access()));
        return new CloudGuard(Optional.of(owner), allowed);
    }
}
