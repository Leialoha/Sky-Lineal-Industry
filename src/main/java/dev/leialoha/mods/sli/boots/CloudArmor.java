package dev.leialoha.mods.sli.boots;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

public final class CloudArmor {
    public static final TagKey<Item> REPAIRS_CLOUD_ARMOR = TagKey.create(Registries.ITEM, SkyLinealIndustry.id("repairs_cloud_armor"));
    public static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, SkyLinealIndustry.id("cloud"));
    public static final ArmorMaterial MATERIAL = new ArmorMaterial(
            15,
            Map.of(ArmorType.BOOTS, 1, ArmorType.LEGGINGS, 2, ArmorType.CHESTPLATE, 3, ArmorType.HELMET, 1, ArmorType.BODY, 3),
            15, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, REPAIRS_CLOUD_ARMOR, ASSET);

    private CloudArmor() {
    }
}
