package dev.leialoha.mods.sli.web;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record WebPayload(List<Strand> strands) implements CustomPacketPayload {
    public static final Type<WebPayload> TYPE = new Type<>(SkyLinealIndustry.id("web"));
    public static final StreamCodec<ByteBuf, WebPayload> STREAM_CODEC =
            Strand.STREAM_CODEC.apply(ByteBufCodecs.list(Web.MAX_STRANDS)).map(WebPayload::new, WebPayload::strands);

    @Override
    public Type<WebPayload> type() {
        return TYPE;
    }
}
