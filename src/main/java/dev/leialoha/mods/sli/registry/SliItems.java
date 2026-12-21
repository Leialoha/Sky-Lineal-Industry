package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.bottle.BottleRocketItem;
import dev.leialoha.mods.sli.boots.CloudArmor;
import dev.leialoha.mods.sli.bottle.CloudInABottleItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SliItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SkyLinealIndustry.MOD_ID);

    public static final DeferredItem<BottleRocketItem> BOTTLE_ROCKET =
            ITEMS.registerItem("bottle_rocket", BottleRocketItem::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<CloudInABottleItem> CLOUD_IN_A_BOTTLE =
            ITEMS.registerItem("cloud_in_a_bottle", CloudInABottleItem::new, properties -> properties.stacksTo(16));

    public static final DeferredItem<Item> CLOUD_BOOTS =
            ITEMS.registerItem("cloud_boots", Item::new, properties -> properties.humanoidArmor(CloudArmor.MATERIAL, ArmorType.BOOTS));

    public static final DeferredItem<BlockItem> SKY_TETHER = ITEMS.registerSimpleBlockItem(SliBlocks.SKY_TETHER);
    public static final DeferredItem<BlockItem> CLOUD_CONDENSER = ITEMS.registerSimpleBlockItem(SliBlocks.CLOUD_CONDENSER);
    public static final DeferredItem<Item> CLOUD_EXPANSION =
            ITEMS.registerItem("cloud_expansion_upgrade", Item::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> CLOUD_DENSITY =
            ITEMS.registerItem("cloud_density_upgrade", Item::new, properties -> properties.stacksTo(16));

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
            event.accept(SKY_TETHER.get());
            event.accept(CLOUD_CONDENSER.get());
            event.accept(CLOUD_EXPANSION.get());
            event.accept(CLOUD_DENSITY.get());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CLOUD_BOOTS.get());
        }
    }
}
