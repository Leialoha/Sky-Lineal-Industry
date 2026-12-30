package dev.leialoha.mods.sli.bottle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.leialoha.mods.sli.registry.SliData;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record ReturnPoint(ResourceKey<Level> dimension, Vec3 position, float yRot, float xRot) {
    public static final MapCodec<ReturnPoint> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(ReturnPoint::dimension),
            Vec3.CODEC.fieldOf("position").forGetter(ReturnPoint::position),
            Codec.FLOAT.fieldOf("y_rot").forGetter(ReturnPoint::yRot),
            Codec.FLOAT.fieldOf("x_rot").forGetter(ReturnPoint::xRot)
    ).apply(instance, ReturnPoint::new));

    public static Optional<ReturnPoint> of(Player player) {
        return player.getData(SliData.RETURN_POINT);
    }

    public static ReturnPoint here(ServerPlayer player) {
        return new ReturnPoint(player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
    }

    static void save(ServerPlayer player) {
        player.setData(SliData.RETURN_POINT, Optional.of(here(player)));
    }
}
