package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record PreviewRequest(BlockPos pos, BlockState state) implements CustomPacketPayload {
    public static final Type<PreviewRequest> TYPE = new Type<>(SkyLinealIndustry.id("preview_request"));
    public static final StreamCodec<ByteBuf, BlockState> STATE_CODEC = ByteBufCodecs.VAR_INT.map(Block::stateById, Block::getId);
    public static final StreamCodec<ByteBuf, PreviewRequest> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PreviewRequest::pos,
            STATE_CODEC, PreviewRequest::state,
            PreviewRequest::new);

    @Override
    public Type<PreviewRequest> type() {
        return TYPE;
    }
}
