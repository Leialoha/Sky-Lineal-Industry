package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AddGuestPayload(int menu, String name) implements CustomPacketPayload {
    public static final Type<AddGuestPayload> TYPE = new Type<>(SkyLinealIndustry.id("add_guest"));
    public static final StreamCodec<ByteBuf, AddGuestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AddGuestPayload::menu,
            ByteBufCodecs.stringUtf8(GuestLists.MAX_NAME), AddGuestPayload::name,
            AddGuestPayload::new);

    @Override
    public Type<AddGuestPayload> type() {
        return TYPE;
    }
}
