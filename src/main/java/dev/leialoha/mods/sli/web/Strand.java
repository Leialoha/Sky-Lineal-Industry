package dev.leialoha.mods.sli.web;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Strand(UUID owner, String name, Kind kind, float yaw, int revision) {
    public static final StreamCodec<ByteBuf, Strand> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Strand::owner,
            ByteBufCodecs.STRING_UTF8, Strand::name,
            ByteBufCodecs.idMapper(index -> Kind.values()[index], Kind::ordinal), Strand::kind,
            ByteBufCodecs.FLOAT, Strand::yaw,
            ByteBufCodecs.VAR_INT, Strand::revision,
            Strand::new);

    public enum Kind {
        CLOUD,
        HOME,
        SPOT
    }
}
