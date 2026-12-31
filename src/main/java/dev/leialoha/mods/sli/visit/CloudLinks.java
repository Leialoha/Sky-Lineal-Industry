package dev.leialoha.mods.sli.visit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.ChanneledWindsBlockEntity;
import dev.leialoha.mods.sli.platform.CloudPlatforms;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class CloudLinks extends SavedData {
    public static final Codec<CloudLinks> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Link.CODEC)
            .xmap(CloudLinks::new, links -> links.links);
    private static final SavedDataType<CloudLinks> TYPE = new SavedDataType<>(SkyLinealIndustry.id("cloud_links"), CloudLinks::new, CODEC);

    private final Map<UUID, Link> links;

    public CloudLinks() {
        this(Map.of());
    }

    private CloudLinks(Map<UUID, Link> links) {
        this.links = new HashMap<>(links);
    }

    public static CloudLinks get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public Optional<Link> find(UUID owner) {
        return Optional.ofNullable(this.links.get(owner));
    }

    public List<UUID> owners() {
        return List.copyOf(this.links.keySet());
    }

    public void record(UUID owner, Link link) {
        if (!link.equals(this.links.put(owner, link))) {
            this.setDirty();
        }
    }

    public void forget(ResourceKey<Level> dimension, BlockPos winds) {
        if (this.links.values().removeIf(link -> link.dimension.equals(dimension) && link.winds.equals(winds))) {
            this.setDirty();
        }
    }

    public Optional<Link> running(MinecraftServer server, UUID owner) {
        Link link = this.links.get(owner);
        if (link == null) {
            return Optional.empty();
        }
        ServerLevel level = server.getLevel(link.dimension);
        if (level != null && (!level.isLoaded(link.winds) || level.getBlockEntity(link.winds) instanceof ChanneledWindsBlockEntity winds && winds.running())) {
            return Optional.of(link);
        }
        this.forget(link.dimension, link.winds);
        return Optional.empty();
    }

    public enum Reach {
        READY,
        LOADING,
        GONE
    }

    public record Link(ResourceKey<Level> dimension, BlockPos winds, BlockPos anchor) {
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Link::dimension),
                BlockPos.CODEC.fieldOf("winds").forGetter(Link::winds),
                BlockPos.CODEC.fieldOf("anchor").forGetter(Link::anchor)
        ).apply(instance, Link::new));

        public Reach reach(MinecraftServer server, UUID owner) {
            ServerLevel level = server.getLevel(this.dimension);
            if (level == null) {
                return Reach.GONE;
            }
            ChunkPos home = ChunkPos.containing(this.anchor);
            for (ChunkPos chunk : List.of(home, ChunkPos.containing(this.winds))) {
                level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, 2);
                if (level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) {
                    return Reach.LOADING;
                }
            }
            if (!level.areEntitiesLoaded(home.pack())) {
                return Reach.LOADING;
            }
            boolean cloud = CloudPlatforms.all(level).stream()
                    .anyMatch(platform -> !platform.isRemoved() && !platform.fading() && platform.owner().filter(owner::equals).isPresent());
            if (!cloud) {
                return Reach.LOADING;
            }
            return level.getBlockEntity(this.winds) instanceof ChanneledWindsBlockEntity winds && winds.running() ? Reach.READY : Reach.GONE;
        }
    }
}
