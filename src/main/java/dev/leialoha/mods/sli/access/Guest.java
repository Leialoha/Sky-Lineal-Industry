package dev.leialoha.mods.sli.access;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Guest(UUID id, String name, Access access) {
    public static final Codec<Guest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Guest::id),
            Codec.STRING.fieldOf("name").forGetter(Guest::name),
            Access.CODEC.fieldOf("access").forGetter(Guest::access)
    ).apply(instance, Guest::new));
    public static final StreamCodec<ByteBuf, Guest> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Guest::id,
            ByteBufCodecs.STRING_UTF8, Guest::name,
            Access.STREAM_CODEC, Guest::access,
            Guest::new);
}
