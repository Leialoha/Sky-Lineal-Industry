package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.registry.SliBlocks;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public final class ChanneledWindsBlock extends BaseEntityBlock {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");

    public ChanneledWindsBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RUNNING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer) {
            Optional<UUID> owner = CloudAccess.ownerAt(level, pos);
            if (owner.isEmpty()) {
                serverPlayer.sendOverlayMessage(Component.translatable("sli.channeled_winds.no_cloud"));
            } else if (!owner.get().equals(player.getUUID())) {
                serverPlayer.sendOverlayMessage(Component.translatable("sli.channeled_winds.not_owner"));
            } else if (level.getBlockEntity(pos) instanceof ChanneledWindsBlockEntity winds) {
                serverPlayer.openMenu(winds);
                GuestLists.send(serverPlayer, Component.empty());
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChanneledWindsBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != SliBlocks.CHANNELED_WINDS_ENTITY.get()) {
            return null;
        }
        return (tickLevel, pos, tickState, winds) -> ((ChanneledWindsBlockEntity) winds).serverTick((ServerLevel) tickLevel, pos, tickState);
    }
}
