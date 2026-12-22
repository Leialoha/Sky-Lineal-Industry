package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//? if >=26.4 {
/*import net.minecraft.core.HolderGetter;
*///?} else {
import net.minecraft.core.HolderLookup;
//?}

public final class SkyHookBlockEntity extends BlockEntity {
    private static final int CHECK_TICKS = 20;
    private List<BlockPos> offsets = new ArrayList<>();

    public SkyHookBlockEntity(BlockPos pos, BlockState state) {
        super(SliBlocks.SKY_HOOK_ENTITY.get(), pos, state);
    }

    public SkyHookTier tier() {
        return this.getBlockState().getBlock() instanceof SkyHookBlock hook ? hook.tier() : SkyHookTier.COPPER;
    }

    public List<BlockPos> links() {
        List<BlockPos> links = new ArrayList<>(this.offsets.size());
        for (BlockPos offset : this.offsets) {
            links.add(this.worldPosition.offset(offset));
        }
        return links;
    }

    public boolean linkedTo(BlockPos other) {
        return this.offsets.contains(other.subtract(this.worldPosition));
    }

    public boolean full() {
        return this.offsets.size() >= this.tier().links();
    }

    void serverTick(ServerLevel level) {
        if (this.offsets.isEmpty() || Math.floorMod(level.getGameTime() + this.worldPosition.asLong(), CHECK_TICKS) != 0) {
            return;
        }
        for (BlockPos other : this.links()) {
            if (other.compareTo(this.worldPosition) > 0 && level.isLoaded(other) && SkyHooks.linked(level, this.worldPosition, other)) {
                SkyHooks.breakIfBlocked(level, this.worldPosition, other);
            }
        }
    }

    void addLink(BlockPos other) {
        BlockPos offset = other.subtract(this.worldPosition);
        if (!this.offsets.contains(offset)) {
            this.offsets.add(offset);
            this.changed();
        }
    }

    void removeLink(BlockPos other) {
        if (this.offsets.remove(other.subtract(this.worldPosition))) {
            this.changed();
        }
    }

    private void changed() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Level level = this.level;
        if (level == null || level.isClientSide()) {
            return;
        }
        for (BlockPos other : this.links()) {
            if (level.getBlockEntity(other) instanceof SkyHookBlockEntity hook) {
                hook.removeLink(pos);
            }
            Block.popResource(level, pos, new ItemStack(SliItems.TETHERING_CABLE.get()));
        }
        this.offsets.clear();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        SkyHooks.REGISTRY.addQuietly(this.level, this.worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null) {
            SkyHooks.REGISTRY.remove(this.level, this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level != null) {
            SkyHooks.REGISTRY.remove(this.level, this.worldPosition);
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
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.offsets = new ArrayList<>(input.read("links", BlockPos.CODEC.listOf()).orElse(List.of()));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("links", BlockPos.CODEC.listOf(), List.copyOf(this.offsets));
    }
}
