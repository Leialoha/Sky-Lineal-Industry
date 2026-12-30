package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SetGuestPayload(int menu, UUID guest, Access access) implements CustomPacketPayload {
    public static final Type<SetGuestPayload> TYPE = new Type<>(SkyLinealIndustry.id("set_guest"));
    public static final StreamCodec<ByteBuf, SetGuestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetGuestPayload::menu,
            UUIDUtil.STREAM_CODEC, SetGuestPayload::guest,
            Access.STREAM_CODEC, SetGuestPayload::access,
            SetGuestPayload::new);

    @Override
    public Type<SetGuestPayload> type() {
        return TYPE;
    }
}
