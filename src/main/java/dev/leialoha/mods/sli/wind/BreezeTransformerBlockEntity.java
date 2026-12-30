package dev.leialoha.mods.sli.wind;

import dev.leialoha.mods.sli.boots.CloudBoots;
import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class BreezeTransformerBlockEntity extends SkyMachineBlockEntity {
    public static final int SLOTS = 1;

    public BreezeTransformerBlockEntity(BlockPos pos, BlockState state) {
        super(SliBlocks.BREEZE_TRANSFORMER_ENTITY.get(), pos, state);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.is(SliItems.CLOUD_BOOTS.get());
    }

    @Override
    protected boolean operates(ServerLevel level, BlockPos pos) {
        return this.running();
    }

    @Override
    protected void work(ServerLevel level, BlockPos pos) {
        ItemStack boots = this.getItem(0);
        if (accepts(boots) && CloudBoots.addCharge(boots, WindNetworks.network(level, pos).spare())) {
            this.setChanged();
        }
    }

    @Override
    protected MachineRegistry registry() {
        return WindNetworks.TRANSFORMERS;
    }

    @Override
    protected int maxOf(ItemStack stack) {
        return accepts(stack) ? 1 : 0;
    }

    @Override
    protected int primaryStat() {
        return this.level instanceof ServerLevel serverLevel ? WindNetworks.network(serverLevel, this.worldPosition).used() : 0;
    }

    @Override
    protected int secondaryStat() {
        return this.level instanceof ServerLevel serverLevel ? WindNetworks.network(serverLevel, this.worldPosition).made() : 0;
    }

    @Override
    protected SkyMachineMenu menu(int containerId, Inventory inventory, ContainerData data) {
        return new SkyMachineMenu(SliBlocks.BREEZE_TRANSFORMER_MENU.get(), containerId, inventory, this, data);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.sli.breeze_transformer");
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }
}
