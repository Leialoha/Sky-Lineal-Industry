package dev.leialoha.mods.sli;

import com.mojang.logging.LogUtils;
import dev.leialoha.mods.sli.registry.SliEntities;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(SkyLinealIndustry.MOD_ID)
public final class SkyLinealIndustry {
    public static final String MOD_ID = "sli";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SkyLinealIndustry(IEventBus modBus) {
        SliEntities.register(modBus);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
