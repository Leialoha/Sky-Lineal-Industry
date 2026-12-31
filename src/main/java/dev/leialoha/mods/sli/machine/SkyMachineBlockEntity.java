package dev.leialoha.mods.sli.machine;

import dev.leialoha.mods.sli.SliServerConfig;
import net.minecraft.core.BlockPos;
//? if >=26.4 {
/*import net.minecraft.core.HolderGetter;
*///?} else {
import net.minecraft.core.HolderLookup;
//?}
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public abstract class SkyMachineBlockEntity extends BaseContainerBlockEntity {
    private static final int CHECK_TICKS = 20;
    private static final float ROTOR_SPEED = 9.0F;

    private NonNullList<ItemStack> items;
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> SkyMachineBlockEntity.this.status();
                case 1 -> SkyMachineBlockEntity.this.primaryStat();
                case 2 -> SkyMachineBlockEntity.this.secondaryStat();
                default -> SkyMachineBlockEntity.this.countdown();
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return SkyMachineMenu.DATA_COUNT;
        }
    };
    private float rotor;
    private float rotorO;

    protected SkyMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
    }

    public static boolean canRun(Level level, BlockPos pos) {
        return pos.getY() >= SliServerConfig.skyHeight()
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1;
    }

    protected boolean operates(ServerLevel level, BlockPos pos) {
        return canRun(level, pos);
    }

    protected int status() {
        return this.running() ? SkyMachineMenu.RUNNING : SkyMachineMenu.STOPPED;
    }

    protected int countdown() {
        return 0;
    }

    protected void work(ServerLevel level, BlockPos pos) {
    }

    protected abstract MachineRegistry registry();

    protected abstract int maxOf(ItemStack stack);

    protected abstract int primaryStat();

    protected abstract int secondaryStat();

    protected abstract SkyMachineMenu menu(int containerId, Inventory inventory, ContainerData data);

    public int count(Item item) {
        int count = 0;
        for (ItemStack stack : this.items) {
            if (stack.is(item)) {
                count++;
            }
        }
        return count;
    }

    public boolean running() {
        return this.getBlockState().getValue(SkyMachineBlock.RUNNING);
    }

    void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % CHECK_TICKS != Math.floorMod(pos.asLong(), CHECK_TICKS)) {
            return;
        }
        this.work(level, pos);
        boolean running = this.operates(level, pos);
        if (running != state.getValue(SkyMachineBlock.RUNNING)) {
            level.setBlock(pos, state.setValue(SkyMachineBlock.RUNNING, running), 3);
            this.registry().changed(level, pos);
        }
    }

    void clientTick(BlockState state) {
        this.rotorO = this.rotor;
        if (state.getValue(SkyMachineBlock.RUNNING)) {
            this.rotor = (this.rotor + ROTOR_SPEED) % 360.0F;
            this.rotorO = this.rotor - ROTOR_SPEED;
        }
    }

    public float rotor(float partialTicks) {
        return this.rotorO + (this.rotor - this.rotorO) * partialTicks;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.registry().add(this.level, this.worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null) {
            this.registry().remove(this.level, this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level != null) {
            this.registry().remove(this.level, this.worldPosition);
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level != null) {
            if (!this.level.isClientSide()) {
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
            }
            this.registry().changed(this.level, this.worldPosition);
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    //? if >=26.4 {
    /*public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
    *///?} else {
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
    //?}
        return this.saveCustomOnly(registries);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        int max = this.maxOf(stack);
        if (max <= 0) {
            return false;
        }
        ItemStack current = this.items.get(slot);
        int others = this.count(stack.getItem()) - (current.is(stack.getItem()) ? 1 : 0);
        return others < max;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return this.menu(containerId, inventory, this.data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
    }
}
