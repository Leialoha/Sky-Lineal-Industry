package dev.leialoha.mods.sli.tether;

import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class SkyTetherBlockEntity extends SkyMachineBlockEntity {
    public static final int SLOTS = 2;

    public SkyTetherBlockEntity(BlockPos pos, BlockState state) {
        super(SliBlocks.SKY_TETHER_ENTITY.get(), pos, state);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.is(SliItems.CLOUD_EXPANSION.get());
    }

    public int range() {
        int expansions = Math.min(SkyTethers.MAX_EXPANSIONS, this.count(SliItems.CLOUD_EXPANSION.get()));
        return SkyTethers.BASE_RANGE + SkyTethers.RANGE_STEP * expansions;
    }

    @Override
    protected MachineRegistry registry() {
        return SkyTethers.REGISTRY;
    }

    @Override
    protected int maxOf(ItemStack stack) {
        return accepts(stack) ? SkyTethers.MAX_EXPANSIONS : 0;
    }

    @Override
    protected int primaryStat() {
        return this.range();
    }

    @Override
    protected int secondaryStat() {
        return 0;
    }

    @Override
    protected SkyMachineMenu menu(int containerId, Inventory inventory, ContainerData data) {
        return new SkyMachineMenu(SliBlocks.SKY_TETHER_MENU.get(), containerId, inventory, this, data);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.sli.sky_tether");
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }
}
