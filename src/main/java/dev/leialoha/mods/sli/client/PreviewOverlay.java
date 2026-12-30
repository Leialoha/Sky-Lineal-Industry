package dev.leialoha.mods.sli.client;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.platform.CloudBuilding;
import dev.leialoha.mods.sli.platform.CloudCellPart;
import dev.leialoha.mods.sli.weight.PreviewRequest;
import dev.leialoha.mods.sli.weight.PreviewResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID, value = Dist.CLIENT)
public final class PreviewOverlay {
    private static final int YELLOW = 0xFFD21F;
    private static final int RED = 0xFF3B30;
    private static final int LINE_ALPHA = 0xFF000000;
    private static final int FILL_ALPHA = 0x40000000;
    private static final float LINE_WIDTH = 3.0F;
    private static final double LIFT = 0.004;
    private static final PreviewRequest NOTHING = new PreviewRequest(BlockPos.ZERO, Blocks.AIR.defaultBlockState());

    private static PreviewRequest asked = NOTHING;
    private static @Nullable PreviewResult result;

    private PreviewOverlay() {
    }

    public static @Nullable PreviewResult current() {
        return result != null && result.request().equals(asked) ? result : null;
    }

    @SubscribeEvent
    static void onRegisterHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(PreviewResult.TYPE, (payload, context) -> result = payload);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            asked = NOTHING;
            result = null;
            return;
        }
        PreviewRequest target = target(minecraft, minecraft.player);
        if (!target.equals(asked)) {
            asked = target;
            ClientPacketDistributor.sendToServer(target);
        }
        PreviewResult shown = current();
        if (shown == null || !shown.strained() && !shown.breaks()) {
            return;
        }
        VoxelShape shape = target.state().getShape(minecraft.level, target.pos());
        if (!shape.isEmpty()) {
            int color = shown.breaks() ? RED : YELLOW;
            Gizmos.cuboid(shape.bounds().move(target.pos()).inflate(LIFT), GizmoStyle.strokeAndFill(LINE_ALPHA | color, LINE_WIDTH, FILL_ALPHA | color));
        }
    }

    private static PreviewRequest target(Minecraft minecraft, LocalPlayer player) {
        BlockHitResult hit = blockHit(minecraft.hitResult);
        if (hit == null || player.isSpectator() || !player.mayBuild()) {
            return NOTHING;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof BlockItem item) {
                BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
                if (!context.canPlace()) {
                    return NOTHING;
                }
                BlockState state = item.getBlock().getStateForPlacement(context);
                return state == null || !state.canSurvive(minecraft.level, context.getClickedPos()) ? NOTHING : new PreviewRequest(context.getClickedPos().immutable(), state);
            }
        }
        return NOTHING;
    }

    private static @Nullable BlockHitResult blockHit(@Nullable HitResult hit) {
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            return block;
        }
        if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof CloudCellPart part) {
            return CloudBuilding.target(part, entity.getLocation()).orElse(null);
        }
        return null;
    }
}
