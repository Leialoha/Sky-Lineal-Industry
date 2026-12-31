package dev.leialoha.mods.sli;

import com.mojang.logging.LogUtils;
import dev.leialoha.mods.sli.access.GuestLists;
import dev.leialoha.mods.sli.flight.SkyFlight;
import dev.leialoha.mods.sli.hook.SkyHooks;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliEntities;
import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.weight.CloudWeights;
import dev.leialoha.mods.sli.weight.PlacementPreview;
import dev.leialoha.mods.sli.weight.StressView;
import dev.leialoha.mods.sli.web.Web;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(SkyLinealIndustry.MOD_ID)
public final class SkyLinealIndustry {
    public static final String MOD_ID = "sli";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SkyLinealIndustry(IEventBus modBus, ModContainer container) {
        SliEntities.register(modBus);
        SliBlocks.register(modBus);
        SliItems.register(modBus);
        SliData.register(modBus);
        CloudBoots.register(modBus);
        SkyFlight.register(modBus);
        SkyHooks.register(modBus);
        GuestLists.register(modBus);
        Web.register(modBus);
        StressView.register(modBus);
        PlacementPreview.register(modBus);
        modBus.addListener(CloudWeights::register);
        container.registerConfig(ModConfig.Type.SYNCED, SliServerConfig.SPEC);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
