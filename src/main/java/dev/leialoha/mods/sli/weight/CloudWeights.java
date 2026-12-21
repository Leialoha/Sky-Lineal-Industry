package dev.leialoha.mods.sli.weight;

import com.mojang.serialization.Codec;
import dev.leialoha.mods.sli.SkyLinealIndustry;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class CloudWeights {
    public static final int MIN_WEIGHT = 1;
    public static final int MAX_WEIGHT = 20;
    private static final float HARDNESS_FACTOR = 2.0F;

    private static final Codec<Integer> WEIGHT_CODEC = ExtraCodecs.intRange(0, MAX_WEIGHT);

    public static final DataMapType<Block, Integer> WEIGHT =
            DataMapType.builder(SkyLinealIndustry.id("cloud_weight"), Registries.BLOCK, WEIGHT_CODEC).build();

    private CloudWeights() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(WEIGHT);
    }

    public static int weight(BlockState state) {
        Integer mapped = state.typeHolder().getData(WEIGHT);
        return mapped != null ? mapped : fromHardness(state.getBlock().defaultDestroyTime());
    }

    public static int fromHardness(float hardness) {
        if (hardness < 0.0F) {
            return MAX_WEIGHT;
        }
        return Mth.clamp(Math.round(hardness * HARDNESS_FACTOR), MIN_WEIGHT, MAX_WEIGHT);
    }
}
