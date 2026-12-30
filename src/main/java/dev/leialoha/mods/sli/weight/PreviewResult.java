package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PreviewResult(PreviewRequest request, boolean strained, boolean breaks) implements CustomPacketPayload {
    public static final Type<PreviewResult> TYPE = new Type<>(SkyLinealIndustry.id("preview_result"));
    public static final StreamCodec<ByteBuf, PreviewResult> STREAM_CODEC = StreamCodec.composite(
            PreviewRequest.STREAM_CODEC, PreviewResult::request,
            ByteBufCodecs.BOOL, PreviewResult::strained,
            ByteBufCodecs.BOOL, PreviewResult::breaks,
            PreviewResult::new);

    @Override
    public Type<PreviewResult> type() {
        return TYPE;
    }
}
