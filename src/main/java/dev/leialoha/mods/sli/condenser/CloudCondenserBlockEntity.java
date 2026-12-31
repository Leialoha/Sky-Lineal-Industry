package dev.leialoha.mods.sli.condenser;

import dev.leialoha.mods.sli.machine.MachineRegistry;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.machine.SkyMachineMenu;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import dev.leialoha.mods.sli.wind.WindConsumer;
import dev.leialoha.mods.sli.wind.WindNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class CloudCondenserBlockEntity extends SkyMachineBlockEntity implements WindConsumer {
    public static final int SLOTS = 4;

    public CloudCondenserBlockEntity(BlockPos pos, BlockState state) {
        super(SliBlocks.CLOUD_CONDENSER_ENTITY.get(), pos, state);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.is(SliItems.CLOUD_EXPANSION.get()) || stack.is(SliItems.CLOUD_DENSITY.get());
    }

    public int expansions() {
        return Math.min(CloudCondensers.MAX_EXPANSIONS, this.count(SliItems.CLOUD_EXPANSION.get()));
    }

    public int densities() {
        return Math.min(CloudCondensers.MAX_DENSITY, this.count(SliItems.CLOUD_DENSITY.get()));
    }

    public int budget() {
        return CloudCondensers.CELLS_PER_TIER * (1 + this.expansions());
    }

    @Override
    public int windDemand() {
        return CloudCondensers.BASE_WIND + this.expansions() + this.densities();
    }

    @Override
    public boolean wantsWind(ServerLevel level, BlockPos pos) {
        return canRun(level, pos);
    }

    @Override
    protected boolean operates(ServerLevel level, BlockPos pos) {
        return canRun(level, pos) && WindNetworks.supply(level, pos) == WindNetworks.Supply.POWERED;
    }

    @Override
    protected int status() {
        if (this.running()) {
            return SkyMachineMenu.RUNNING;
        }
        return this.level != null && canRun(this.level, this.worldPosition) ? SkyMachineMenu.NO_WIND : SkyMachineMenu.STOPPED;
    }

    @Override
    protected int countdown() {
        return !this.running() && this.level instanceof ServerLevel serverLevel ? CloudCondensers.countdownSeconds(serverLevel, this.worldPosition) : 0;
    }

    @Override
    protected MachineRegistry registry() {
        return CloudCondensers.REGISTRY;
    }

    @Override
    protected int maxOf(ItemStack stack) {
        if (stack.is(SliItems.CLOUD_EXPANSION.get())) {
            return CloudCondensers.MAX_EXPANSIONS;
        }
        return stack.is(SliItems.CLOUD_DENSITY.get()) ? CloudCondensers.MAX_DENSITY : 0;
    }

    @Override
    protected int primaryStat() {
        return this.budget();
    }

    @Override
    protected int secondaryStat() {
        return this.densities();
    }

    @Override
    protected SkyMachineMenu menu(int containerId, Inventory inventory, ContainerData data) {
        return new SkyMachineMenu(SliBlocks.CLOUD_CONDENSER_MENU.get(), containerId, inventory, this, data);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.sli.cloud_condenser");
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }
}
