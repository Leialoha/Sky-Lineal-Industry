package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.registry.SliBlocks;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public final class SkyHookBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> SUPPORT = EnumProperty.create("support", Direction.class, side -> side != Direction.DOWN);
    private static final VoxelShape CEILING = Block.box(5.0, 2.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape NORTH_WALL = Block.box(5.0, 2.0, 0.0, 11.0, 11.0, 9.0);
    private static final VoxelShape SOUTH_WALL = Block.box(5.0, 2.0, 7.0, 11.0, 11.0, 16.0);
    private static final VoxelShape WEST_WALL = Block.box(0.0, 2.0, 5.0, 9.0, 11.0, 11.0);
    private static final VoxelShape EAST_WALL = Block.box(7.0, 2.0, 5.0, 16.0, 11.0, 11.0);
    private final SkyHookTier tier;

    public SkyHookBlock(SkyHookTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any().setValue(SUPPORT, Direction.UP));
    }

    public SkyHookTier tier() {
        return this.tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SUPPORT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction side : context.getNearestLookingDirections()) {
            if (side == Direction.DOWN) {
                continue;
            }
            BlockState state = this.defaultBlockState().setValue(SUPPORT, side);
            if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
                return state;
            }
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction side = state.getValue(SUPPORT);
        BlockPos support = pos.relative(side);
        return side == Direction.UP
                ? Block.canSupportCenter(level, support, Direction.DOWN)
                : level.getBlockState(support).isFaceSturdy(level, support, side.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.canSurvive(level, pos)
                ? super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random)
                : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(SUPPORT, rotation.rotate(state.getValue(SUPPORT)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(SUPPORT, mirror.mirror(state.getValue(SUPPORT)));
    }

    private static VoxelShape shape(BlockState state) {
        return switch (state.getValue(SUPPORT)) {
            case NORTH -> NORTH_WALL;
            case SOUTH -> SOUTH_WALL;
            case WEST -> WEST_WALL;
            case EAST -> EAST_WALL;
            default -> CEILING;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof Player player
                && SkyHooks.clip(player).riding()) {
            return Shapes.empty();
        }
        return shape(state);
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
