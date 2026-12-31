package dev.leialoha.mods.sli.access;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.syncher.EntityDataSerializer;

public record CloudGuard(Optional<UUID> owner, Map<UUID, Access> allowed) {
    public static final CloudGuard OPEN = new CloudGuard(Optional.empty(), Map.of());
    public static final StreamCodec<ByteBuf, CloudGuard> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), CloudGuard::owner,
            ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, Access.STREAM_CODEC, CloudGuests.MAX_GUESTS), CloudGuard::copyAllowed,
            CloudGuard::new);
    public static final EntityDataSerializer<CloudGuard> SERIALIZER = EntityDataSerializer.forValueType(STREAM_CODEC);

    public CloudGuard {
        allowed = Map.copyOf(allowed);
    }

    private HashMap<UUID, Access> copyAllowed() {
        return new HashMap<>(this.allowed);
    }

    public Access accessOf(UUID player) {
        if (this.owner.isEmpty() || this.owner.get().equals(player)) {
            return Access.BUILD;
        }
        return this.allowed.getOrDefault(player, Access.NONE);
    }
}
