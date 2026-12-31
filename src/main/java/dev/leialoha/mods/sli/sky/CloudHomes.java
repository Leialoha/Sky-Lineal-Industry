package dev.leialoha.mods.sli.sky;

import com.mojang.serialization.Codec;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class CloudHomes extends SavedData {
    public static final Codec<CloudHomes> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BlockPos.CODEC)
            .xmap(CloudHomes::new, homes -> homes.anchors);
    private static final SavedDataType<CloudHomes> TYPE = new SavedDataType<>(SkyLinealIndustry.id("cloud_homes"), CloudHomes::new, CODEC);

    private final Map<UUID, BlockPos> anchors;

    public CloudHomes() {
        this(Map.of());
    }

    private CloudHomes(Map<UUID, BlockPos> anchors) {
        this.anchors = new HashMap<>(anchors);
    }

    public static CloudHomes get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<BlockPos> find(UUID owner) {
        return Optional.ofNullable(this.anchors.get(owner));
    }

    public void record(UUID owner, BlockPos anchor) {
        if (!anchor.equals(this.anchors.put(owner, anchor.immutable()))) {
            this.setDirty();
        }
    }

    public void forget(UUID owner, BlockPos anchor) {
        if (this.anchors.remove(owner, anchor)) {
            this.setDirty();
        }
    }
}
