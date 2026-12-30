package dev.leialoha.mods.sli.sky;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record MoveCloudPayload(int menu, boolean start) implements CustomPacketPayload {
    public static final Type<MoveCloudPayload> TYPE = new Type<>(SkyLinealIndustry.id("move_cloud"));
    public static final StreamCodec<ByteBuf, MoveCloudPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MoveCloudPayload::menu,
            ByteBufCodecs.BOOL, MoveCloudPayload::start,
            MoveCloudPayload::new);

    @Override
    public Type<MoveCloudPayload> type() {
        return TYPE;
    }
}
