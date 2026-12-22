package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class SkyHookBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(5.0, 2.0, 5.0, 11.0, 16.0, 11.0);
    private final SkyHookTier tier;

    public SkyHookBlock(SkyHookTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public SkyHookTier tier() {
        return this.tier;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof Player player
                && SkyHooks.clip(player).riding()) {
            return Shapes.empty();
        }
        return SHAPE;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != SliBlocks.SKY_HOOK_ENTITY.get()) {
            return null;
        }
        return (tickLevel, pos, tickState, hook) -> ((SkyHookBlockEntity) hook).serverTick((ServerLevel) tickLevel);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SkyHookBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return stack.is(SliItems.TETHERING_CABLE.get()) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!SkyHooks.wearingHarness(player)) {
            if (player instanceof ServerPlayer serverPlayer) {
                SkyHooks.tell(serverPlayer, "sli.hook.no_harness");
            }
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            SkyHooks.use(serverPlayer, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
