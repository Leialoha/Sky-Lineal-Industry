package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.boots.CloudArmor;
import dev.leialoha.mods.sli.boots.CloudBootsItem;
import dev.leialoha.mods.sli.visit.WindInABottleItem;
import dev.leialoha.mods.sli.wind.BreezeTransformerItem;
import dev.leialoha.mods.sli.balloon.BalloonItem;
import dev.leialoha.mods.sli.bottle.BottleRocketItem;
import dev.leialoha.mods.sli.bottle.CloudInABottleItem;
import dev.leialoha.mods.sli.hook.HarnessItem;
import dev.leialoha.mods.sli.hook.RopeItem;
import dev.leialoha.mods.sli.hook.TetheringCableItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SliItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SkyLinealIndustry.MOD_ID);

    public static final DeferredItem<BottleRocketItem> BOTTLE_ROCKET =
            ITEMS.registerItem("bottle_rocket", BottleRocketItem::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<CloudInABottleItem> CLOUD_IN_A_BOTTLE =
            ITEMS.registerItem("cloud_in_a_bottle", CloudInABottleItem::new, properties -> properties.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
    public static final DeferredItem<WindInABottleItem> WIND_IN_A_BOTTLE =
            ITEMS.registerItem("wind_in_a_bottle", WindInABottleItem::new, properties -> properties.stacksTo(16));

    public static final DeferredItem<CloudBootsItem> CLOUD_BOOTS =
            ITEMS.registerItem("cloud_boots", CloudBootsItem::new, properties -> properties.humanoidArmor(CloudArmor.MATERIAL, ArmorType.BOOTS));

    public static final DeferredItem<HarnessItem> HARNESS =
            ITEMS.registerItem("harness", HarnessItem::new, properties -> properties.stacksTo(1).equippable(EquipmentSlot.CHEST));
    public static final DeferredItem<RopeItem> ROPE = ITEMS.registerItem("rope", RopeItem::new);
    public static final DeferredItem<TetheringCableItem> TETHERING_CABLE =
            ITEMS.registerItem("tethering_cable", TetheringCableItem::new, properties -> properties.stacksTo(16));
    public static final Map<DyeColor, DeferredItem<BalloonItem>> BALLOONS = balloons();
    public static final DeferredItem<BlockItem> COPPER_SKY_HOOK = ITEMS.registerSimpleBlockItem(SliBlocks.COPPER_SKY_HOOK);
    public static final DeferredItem<BlockItem> IRON_SKY_HOOK = ITEMS.registerSimpleBlockItem(SliBlocks.IRON_SKY_HOOK);
    public static final DeferredItem<BlockItem> DIAMOND_SKY_HOOK = ITEMS.registerSimpleBlockItem(SliBlocks.DIAMOND_SKY_HOOK);
    public static final DeferredItem<BlockItem> CLOUD_CONDENSER = ITEMS.registerSimpleBlockItem(SliBlocks.CLOUD_CONDENSER);
    public static final DeferredItem<BlockItem> CHANNELED_WINDS = ITEMS.registerSimpleBlockItem(SliBlocks.CHANNELED_WINDS);
    public static final DeferredItem<BreezeTransformerItem> BREEZE_TRANSFORMER = ITEMS.registerItem("breeze_transformer",
            properties -> new BreezeTransformerItem(SliBlocks.BREEZE_TRANSFORMER.get(), properties), properties -> properties.useBlockDescriptionPrefix());
    public static final DeferredItem<Item> CLOUD_EXPANSION =
            ITEMS.registerItem("cloud_expansion_upgrade", Item::new, properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> CLOUD_DENSITY =
            ITEMS.registerItem("cloud_density_upgrade", Item::new, properties -> properties.stacksTo(16));

    private SliItems() {
    }

    private static Map<DyeColor, DeferredItem<BalloonItem>> balloons() {
        Map<DyeColor, DeferredItem<BalloonItem>> balloons = new EnumMap<>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            balloons.put(color, ITEMS.registerItem(color.getSerializedName() + "_balloon", properties -> new BalloonItem(color, properties), properties -> properties.stacksTo(16)));
        }
        return balloons;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(SliItems::addToTabs);
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BOTTLE_ROCKET.get());
            event.accept(CLOUD_IN_A_BOTTLE.get());
            event.accept(WIND_IN_A_BOTTLE.get());
            event.accept(COPPER_SKY_HOOK.get());
            event.accept(IRON_SKY_HOOK.get());
            event.accept(DIAMOND_SKY_HOOK.get());
            event.accept(TETHERING_CABLE.get());
            event.accept(ROPE.get());
            BALLOONS.values().forEach(balloon -> event.accept(balloon.get()));
            event.accept(BreezeTransformerItem.stack(false));
            event.accept(BreezeTransformerItem.stack(true));
            event.accept(CLOUD_CONDENSER.get());
            event.accept(CHANNELED_WINDS.get());
            event.accept(CLOUD_EXPANSION.get());
            event.accept(CLOUD_DENSITY.get());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CLOUD_BOOTS.get());
            event.accept(HARNESS.get());
        }
    }
}
