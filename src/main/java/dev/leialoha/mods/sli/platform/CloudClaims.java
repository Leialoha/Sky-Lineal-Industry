package dev.leialoha.mods.sli.platform;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.syncher.EntityDataSerializer;

public record CloudClaims(List<Claim> claims) {
    public static final CloudClaims EMPTY = new CloudClaims(List.of());
    public static final StreamCodec<ByteBuf, CloudClaims> STREAM_CODEC =
            Claim.STREAM_CODEC.apply(ByteBufCodecs.list(CloudLayout.MAX_TOTAL_CELLS)).map(CloudClaims::new, CloudClaims::claims);
    public static final EntityDataSerializer<CloudClaims> SERIALIZER = EntityDataSerializer.forValueType(STREAM_CODEC);

    public CloudClaims {
        claims = List.copyOf(claims);
    }

    public static CloudClaims of(Map<CloudLayout.Cell, Integer> density) {
        List<Claim> claims = new ArrayList<>(density.size());
        density.forEach((cell, level) -> claims.add(new Claim(cell.x(), cell.z(), level)));
        claims.sort(Comparator.comparingInt(Claim::z).thenComparingInt(Claim::x));
        return new CloudClaims(claims);
    }

    public record Claim(int x, int z, int density) {
        public static final StreamCodec<ByteBuf, Claim> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Claim::x,
                ByteBufCodecs.VAR_INT, Claim::z,
                ByteBufCodecs.VAR_INT, Claim::density,
                Claim::new);

        public CloudLayout.Cell cell() {
            return new CloudLayout.Cell(this.x, this.z);
        }
    }
}
