package dev.leialoha.mods.sli.boots;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record BootsChargePayload(Action action) implements CustomPacketPayload {
    public static final Type<BootsChargePayload> TYPE = new Type<>(SkyLinealIndustry.id("boots_charge"));
    public static final StreamCodec<ByteBuf, BootsChargePayload> STREAM_CODEC =
            ByteBufCodecs.idMapper(index -> Action.values()[index], Action::ordinal).map(BootsChargePayload::new, BootsChargePayload::action);

    public enum Action {
        START,
        RELEASE,
        CANCEL
    }

    @Override
    public Type<BootsChargePayload> type() {
        return TYPE;
    }
}
