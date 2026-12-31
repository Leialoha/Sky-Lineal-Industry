package dev.leialoha.mods.sli.wind;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public interface WindConsumer {
    int windDemand();

    boolean wantsWind(ServerLevel level, BlockPos pos);

    default boolean yieldsToOthers() {
        return false;
    }
}
