package dev.leialoha.mods.sli.condenser;

import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.machine.SkyMachineBlockEntity;
import dev.leialoha.mods.sli.registry.SliBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class CloudCondenserBlock extends SkyMachineBlock {
    public CloudCondenserBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockEntityType<? extends SkyMachineBlockEntity> machineType() {
        return SliBlocks.CLOUD_CONDENSER_ENTITY.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CloudCondenserBlockEntity(pos, state);
    }
}
