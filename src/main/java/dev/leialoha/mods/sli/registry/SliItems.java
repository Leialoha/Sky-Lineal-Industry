package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.bottle.BottleRocketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SliItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SkyLinealIndustry.MOD_ID);

    public static final DeferredItem<BottleRocketItem> BOTTLE_ROCKET =
            ITEMS.registerItem("bottle_rocket", BottleRocketItem::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> CLOUD_IN_A_BOTTLE =
            ITEMS.registerItem("cloud_in_a_bottle", Item::new, properties -> properties.stacksTo(16));

    private SliItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(SliItems::addToTabs);
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BOTTLE_ROCKET.get());
            event.accept(CLOUD_IN_A_BOTTLE.get());
        }
    }
}
