package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record HookPayload(Action action, BlockPos from, BlockPos to, float rope) implements CustomPacketPayload {
    public static final Type<HookPayload> TYPE = new Type<>(SkyLinealIndustry.id("hook"));
    public static final StreamCodec<ByteBuf, HookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Action.values()[index], Action::ordinal), HookPayload::action,
            BlockPos.STREAM_CODEC, HookPayload::from,
            BlockPos.STREAM_CODEC, HookPayload::to,
            ByteBufCodecs.FLOAT, HookPayload::rope,
            HookPayload::new);

    public enum Action {
        RELEASE,
        ROPE,
        RIDE
    }

    public static HookPayload release() {
        return new HookPayload(Action.RELEASE, BlockPos.ZERO, BlockPos.ZERO, 0.0F);
    }

    public static HookPayload rope(float rope) {
        return new HookPayload(Action.ROPE, BlockPos.ZERO, BlockPos.ZERO, rope);
    }

    public static HookPayload ride(BlockPos from, BlockPos to) {
        return new HookPayload(Action.RIDE, from, to, 0.0F);
    }

    @Override
    public Type<HookPayload> type() {
        return TYPE;
    }
}
