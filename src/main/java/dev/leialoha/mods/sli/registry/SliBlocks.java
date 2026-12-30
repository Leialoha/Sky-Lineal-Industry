package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.access.ChanneledWindsBlock;
import dev.leialoha.mods.sli.access.ChanneledWindsBlockEntity;
import dev.leialoha.mods.sli.access.ChanneledWindsMenu;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlock;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHookBlock;
import dev.leialoha.mods.sli.hook.SkyHookBlockEntity;
import dev.leialoha.mods.sli.hook.SkyHookTier;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlock;
import dev.leialoha.mods.sli.wind.BreezeTransformerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
//? if >=26.4 {
/*import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
*///?} else {
import net.minecraft.world.level.block.SoundType;
//?}
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SliBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SkyLinealIndustry.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SkyLinealIndustry.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SkyLinealIndustry.MOD_ID);
    //? if >=26.4 {
    /*private static final ResourceKey<BlockSoundSet> COPPER_SOUND = BlockSoundSets.COPPER;
    private static final ResourceKey<BlockSoundSet> CONDENSER_SOUND = BlockSoundSets.METAL;
    private static final ResourceKey<BlockSoundSet> HOOK_SOUND = BlockSoundSets.CHAIN;
    *///?} else {
    private static final SoundType COPPER_SOUND = SoundType.COPPER;
    private static final SoundType CONDENSER_SOUND = SoundType.METAL;
    private static final SoundType HOOK_SOUND = SoundType.CHAIN;
    //?}

    public static final DeferredBlock<SkyHookBlock> COPPER_SKY_HOOK = BLOCKS.registerBlock("copper_sky_hook",
            properties -> new SkyHookBlock(SkyHookTier.COPPER, properties),
            properties -> properties.mapColor(MapColor.COLOR_ORANGE).strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(COPPER_SOUND).noOcclusion());
    public static final DeferredBlock<SkyHookBlock> IRON_SKY_HOOK = BLOCKS.registerBlock("iron_sky_hook",
            properties -> new SkyHookBlock(SkyHookTier.IRON, properties),
            properties -> properties.mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(HOOK_SOUND).noOcclusion());
    public static final DeferredBlock<SkyHookBlock> DIAMOND_SKY_HOOK = BLOCKS.registerBlock("diamond_sky_hook",
            properties -> new SkyHookBlock(SkyHookTier.DIAMOND, properties),
            properties -> properties.mapColor(MapColor.DIAMOND).strength(4.0F, 6.0F).requiresCorrectToolForDrops().sound(HOOK_SOUND).noOcclusion());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SkyHookBlockEntity>> SKY_HOOK_ENTITY = BLOCK_ENTITIES.register("sky_hook",
            () -> new BlockEntityType<>(SkyHookBlockEntity::new, COPPER_SKY_HOOK.get(), IRON_SKY_HOOK.get(), DIAMOND_SKY_HOOK.get()));

    public static final DeferredBlock<CloudCondenserBlock> CLOUD_CONDENSER = BLOCKS.registerBlock("cloud_condenser", CloudCondenserBlock::new,
            properties -> properties.mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(CONDENSER_SOUND).noOcclusion());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CloudCondenserBlockEntity>> CLOUD_CONDENSER_ENTITY = BLOCK_ENTITIES.register("cloud_condenser",
            () -> new BlockEntityType<>(CloudCondenserBlockEntity::new, CLOUD_CONDENSER.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<SkyMachineMenu>> CLOUD_CONDENSER_MENU = MENUS.register("cloud_condenser",
            () -> new MenuType<>((id, inventory) -> SkyMachineMenu.client(SliBlocks.CLOUD_CONDENSER_MENU.get(), id, inventory,
                    CloudCondenserBlockEntity.SLOTS, CloudCondenserBlockEntity::accepts), FeatureFlags.VANILLA_SET));

    public static final DeferredBlock<BreezeTransformerBlock> BREEZE_TRANSFORMER = BLOCKS.registerBlock("breeze_transformer", BreezeTransformerBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(COPPER_SOUND).noOcclusion());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreezeTransformerBlockEntity>> BREEZE_TRANSFORMER_ENTITY = BLOCK_ENTITIES.register("breeze_transformer",
            () -> new BlockEntityType<>(BreezeTransformerBlockEntity::new, BREEZE_TRANSFORMER.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<SkyMachineMenu>> BREEZE_TRANSFORMER_MENU = MENUS.register("breeze_transformer",
            () -> new MenuType<>((id, inventory) -> SkyMachineMenu.client(SliBlocks.BREEZE_TRANSFORMER_MENU.get(), id, inventory,
                    BreezeTransformerBlockEntity.SLOTS, BreezeTransformerBlockEntity::accepts), FeatureFlags.VANILLA_SET));

    public static final DeferredBlock<ChanneledWindsBlock> CHANNELED_WINDS = BLOCKS.registerBlock("channeled_winds", ChanneledWindsBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(COPPER_SOUND));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChanneledWindsBlockEntity>> CHANNELED_WINDS_ENTITY = BLOCK_ENTITIES.register("channeled_winds",
            () -> new BlockEntityType<>(ChanneledWindsBlockEntity::new, CHANNELED_WINDS.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<ChanneledWindsMenu>> CHANNELED_WINDS_MENU = MENUS.register("channeled_winds",
            () -> new MenuType<>((id, inventory) -> new ChanneledWindsMenu(id), FeatureFlags.VANILLA_SET));

    private SliBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
    }
}
