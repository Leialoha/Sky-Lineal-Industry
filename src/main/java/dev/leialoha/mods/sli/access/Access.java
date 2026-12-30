package dev.leialoha.mods.sli.access;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

public enum Access implements StringRepresentable {
    NONE("none"),
    VISIT("visit"),
    BUILD("build");

    public static final Codec<Access> CODEC = StringRepresentable.fromEnum(Access::values);
    public static final StreamCodec<ByteBuf, Access> STREAM_CODEC = ByteBufCodecs.idMapper(index -> values()[index], Access::ordinal);

    private final String name;

    Access(String name) {
        this.name = name;
    }

    public boolean allows(Access needed) {
        return this.compareTo(needed) >= 0;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
