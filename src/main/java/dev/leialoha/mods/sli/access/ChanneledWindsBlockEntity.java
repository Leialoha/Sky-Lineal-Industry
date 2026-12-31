package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.platform.CloudPlatformEntity;
import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.sky.CloudMoves;
import dev.leialoha.mods.sli.visit.CloudLinks;
import dev.leialoha.mods.sli.web.CloudModel;
import dev.leialoha.mods.sli.web.CloudModels;
import dev.leialoha.mods.sli.wind.WindConsumer;
import dev.leialoha.mods.sli.wind.WindNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ChanneledWindsBlockEntity extends BlockEntity implements MenuProvider, WindConsumer {
    public static final int IDLE_WIND = 1;
    private static final int CHECK_TICKS = 20;
    private static final int CAPTURE_CHECKS = 10;
    private int checks;
    private boolean unloaded;

    public ChanneledWindsBlockEntity(BlockPos pos, BlockState state) {
        super(SliBlocks.CHANNELED_WINDS_ENTITY.get(), pos, state);
    }

    public boolean running() {
        return this.getBlockState().getValue(ChanneledWindsBlock.RUNNING);
    }

    private int spareWind() {
        return this.level instanceof ServerLevel serverLevel ? WindNetworks.network(serverLevel, this.worldPosition).spare() : 0;
    }

    @Override
    public int windDemand() {
        return IDLE_WIND;
    }

    @Override
    public boolean wantsWind(ServerLevel level, BlockPos pos) {
        return CloudAccess.ownerAt(level, pos).isPresent();
    }

    @Override
    public boolean yieldsToOthers() {
        return true;
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % CHECK_TICKS != Math.floorMod(pos.asLong(), CHECK_TICKS)) {
            return;
        }
        boolean running = WindNetworks.supply(level, pos) == WindNetworks.Supply.POWERED;
        if (running != state.getValue(ChanneledWindsBlock.RUNNING)) {
            level.setBlock(pos, state.setValue(ChanneledWindsBlock.RUNNING, running), 3);
        }
        CloudLinks links = CloudLinks.get(level.getServer());
        CloudPlatformEntity cloud = running ? CloudAccess.mainAt(level, pos).orElse(null) : null;
        if (cloud == null || cloud.owner().isEmpty()) {
            links.forget(level.dimension(), pos);
        } else if (links.running(level.getServer(), cloud.owner().get()).filter(link -> !link.winds().equals(pos) && link.dimension().equals(level.dimension())).isEmpty()) {
            links.record(cloud.owner().get(), new CloudLinks.Link(level.dimension(), pos.immutable(), cloud.anchor()));
            if (this.checks++ % CAPTURE_CHECKS == 0) {
                CloudModels.update(level.getServer(), cloud.owner().get(), CloudModel.capture(level, cloud));
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        WindNetworks.CHANNELS.add(this.level, this.worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!this.unloaded && this.level instanceof ServerLevel serverLevel) {
            CloudLinks.get(serverLevel.getServer()).forget(serverLevel.dimension(), this.worldPosition);
        }
        if (this.level != null) {
            WindNetworks.CHANNELS.remove(this.level, this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.unloaded = true;
        if (this.level != null) {
            WindNetworks.CHANNELS.remove(this.level, this.worldPosition);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.sli.channeled_winds");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ChanneledWindsMenu(containerId, ContainerLevelAccess.create(this.level, this.worldPosition), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> ChanneledWindsBlockEntity.this.running() ? 1 : 0;
                    case 1 -> ChanneledWindsBlockEntity.this.spareWind();
                    default -> CloudMoves.secondsLeft(player.getUUID());
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return ChanneledWindsMenu.DATA_COUNT;
            }
        });
    }
}
