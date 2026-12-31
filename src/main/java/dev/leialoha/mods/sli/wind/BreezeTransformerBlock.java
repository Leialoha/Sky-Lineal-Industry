package dev.leialoha.mods.sli.wind;

import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.registry.SliBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class BreezeTransformerBlock extends SkyMachineBlock {
    public BreezeTransformerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockEntityType<? extends SkyMachineBlockEntity> machineType() {
        return SliBlocks.BREEZE_TRANSFORMER_ENTITY.get();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return BreezeTransformerItem.stack(state.getValue(RUNNING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BreezeTransformerBlockEntity(pos, state);
    }
}
