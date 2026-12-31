package dev.leialoha.mods.sli.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class CloudHomes extends SavedData {
    public static final Codec<CloudHomes> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Home.CODEC)
            .xmap(CloudHomes::new, homes -> homes.homes);
    private static final SavedDataType<CloudHomes> TYPE = new SavedDataType<>(SkyLinealIndustry.id("cloud_homes"), CloudHomes::new, CODEC);

    private final Map<UUID, Home> homes;

    public CloudHomes() {
        this(Map.of());
    }

    private CloudHomes(Map<UUID, Home> homes) {
        this.homes = new HashMap<>(homes);
    }

    public static CloudHomes get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<Home> find(UUID owner) {
        return Optional.ofNullable(this.homes.get(owner));
    }

    public void record(UUID owner, Home home) {
        if (!home.equals(this.homes.put(owner, home))) {
            this.setDirty();
        }
    }

    public void recordIfUnknown(UUID owner, Home home) {
        if (this.homes.putIfAbsent(owner, home) == null) {
            this.setDirty();
        }
    }

    public void forget(UUID owner, Home home) {
        if (this.homes.remove(owner, home)) {
            this.setDirty();
        }
    }

    public record Home(ResourceKey<Level> dimension, BlockPos anchor) {
        private static final Codec<Home> FULL_CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Home::dimension),
                BlockPos.CODEC.fieldOf("anchor").forGetter(Home::anchor)
        ).apply(instance, Home::new));
        public static final Codec<Home> CODEC = Codec.withAlternative(FULL_CODEC, BlockPos.CODEC, anchor -> new Home(CloudsDimension.LEVEL, anchor));

        public Home {
            anchor = anchor.immutable();
        }

        public static Home of(CloudPlatformEntity cloud) {
            return new Home(cloud.level().dimension(), cloud.anchor());
        }

        public boolean inTheClouds() {
            return this.dimension.equals(CloudsDimension.LEVEL);
        }
    }
}
