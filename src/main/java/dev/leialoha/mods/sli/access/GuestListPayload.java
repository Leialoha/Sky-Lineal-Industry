package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record GuestListPayload(int menu, List<Guest> guests, Component notice) implements CustomPacketPayload {
    public static final Type<GuestListPayload> TYPE = new Type<>(SkyLinealIndustry.id("guest_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuestListPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GuestListPayload::menu,
            Guest.STREAM_CODEC.apply(ByteBufCodecs.list(CloudGuests.MAX_GUESTS)), GuestListPayload::guests,
            ComponentSerialization.STREAM_CODEC, GuestListPayload::notice,
            GuestListPayload::new);

    @Override
    public Type<GuestListPayload> type() {
        return TYPE;
    }
}
