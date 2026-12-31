package dev.leialoha.mods.sli.flight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record LiftPayload(double speed) implements CustomPacketPayload {
    public static final Type<LiftPayload> TYPE = new Type<>(SkyLinealIndustry.id("lift"));
    public static final StreamCodec<ByteBuf, LiftPayload> STREAM_CODEC = ByteBufCodecs.DOUBLE.map(LiftPayload::new, LiftPayload::speed);

    @Override
    public Type<LiftPayload> type() {
        return TYPE;
    }
}
