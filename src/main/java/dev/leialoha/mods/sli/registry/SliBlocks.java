package dev.leialoha.mods.sli.registry;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.tether.SkyTetherBlock;
import dev.leialoha.mods.sli.tether.SkyTetherBlockEntity;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlock;
import dev.leialoha.mods.sli.condenser.CloudCondenserBlockEntity;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SliBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SkyLinealIndustry.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SkyLinealIndustry.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SkyLinealIndustry.MOD_ID);

    public static final DeferredBlock<SkyTetherBlock> SKY_TETHER = BLOCKS.registerBlock("sky_tether", SkyTetherBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion());

    public static final Supplier<BlockEntityType<SkyTetherBlockEntity>> SKY_TETHER_ENTITY = BLOCK_ENTITIES.register("sky_tether",
            () -> new BlockEntityType<>(SkyTetherBlockEntity::new, SKY_TETHER.get()));

    public static final Supplier<MenuType<SkyMachineMenu>> SKY_TETHER_MENU = MENUS.register("sky_tether",
            () -> new MenuType<>((id, inventory) -> SkyMachineMenu.client(SliBlocks.SKY_TETHER_MENU.get(), id, inventory,
                    SkyTetherBlockEntity.SLOTS, SkyTetherBlockEntity::accepts), FeatureFlags.VANILLA_SET));

    public static final DeferredBlock<CloudCondenserBlock> CLOUD_CONDENSER = BLOCKS.registerBlock("cloud_condenser", CloudCondenserBlock::new,
            properties -> properties.mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion());

    public static final Supplier<BlockEntityType<CloudCondenserBlockEntity>> CLOUD_CONDENSER_ENTITY = BLOCK_ENTITIES.register("cloud_condenser",
            () -> new BlockEntityType<>(CloudCondenserBlockEntity::new, CLOUD_CONDENSER.get()));

    public static final Supplier<MenuType<SkyMachineMenu>> CLOUD_CONDENSER_MENU = MENUS.register("cloud_condenser",
            () -> new MenuType<>((id, inventory) -> SkyMachineMenu.client(SliBlocks.CLOUD_CONDENSER_MENU.get(), id, inventory,
                    CloudCondenserBlockEntity.SLOTS, CloudCondenserBlockEntity::accepts), FeatureFlags.VANILLA_SET));

    private SliBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
    }
}
