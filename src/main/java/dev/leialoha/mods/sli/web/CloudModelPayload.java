package dev.leialoha.mods.sli.web;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CloudModelPayload(UUID owner, int revision, CloudModel model) implements CustomPacketPayload {
    public static final Type<CloudModelPayload> TYPE = new Type<>(SkyLinealIndustry.id("cloud_model"));
    public static final StreamCodec<ByteBuf, CloudModelPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CloudModelPayload::owner,
            ByteBufCodecs.VAR_INT, CloudModelPayload::revision,
            CloudModel.STREAM_CODEC, CloudModelPayload::model,
            CloudModelPayload::new);

    @Override
    public Type<CloudModelPayload> type() {
        return TYPE;
    }
}
