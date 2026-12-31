package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record StressPayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<StressPayload> TYPE = new Type<>(SkyLinealIndustry.id("stress"));
    public static final StreamCodec<ByteBuf, StressPayload> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(StressView.MAX_BLOCKS)).map(StressPayload::new, StressPayload::entries);

    public record Entry(BlockPos pos, int stress) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Entry::pos,
                ByteBufCodecs.VAR_INT, Entry::stress,
                Entry::new);
    }

    @Override
    public Type<StressPayload> type() {
        return TYPE;
    }
}
