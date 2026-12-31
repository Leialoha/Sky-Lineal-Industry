package dev.leialoha.mods.sli.visit;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.leialoha.mods.sli.bottle.ReturnPoint;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

public record Visit(UUID host, ReturnPoint from) {
    public static final MapCodec<Visit> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("host").forGetter(Visit::host),
            ReturnPoint.CODEC.fieldOf("from").forGetter(Visit::from)
    ).apply(instance, Visit::new));
}
