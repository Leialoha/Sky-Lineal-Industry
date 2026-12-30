package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class PlacementPreview {
    private static final int UPDATE_TICKS = 4;
    private static final double RANGE_MARGIN = 2.0;
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private PlacementPreview() {
    }

    private static final class Watch {
        final PreviewRequest request;
        long seen = -1L;

        Watch(PreviewRequest request) {
            this.request = request;
        }
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(PlacementPreview::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(PreviewRequest.TYPE, PreviewRequest.STREAM_CODEC, PlacementPreview::handle)
                .playToClient(PreviewResult.TYPE, PreviewResult.STREAM_CODEC);
    }

    private static void handle(PreviewRequest request, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            if (request.state().isAir()) {
                WATCHES.remove(player.getUUID());
            } else {
                WATCHES.put(player.getUUID(), new Watch(request));
            }
        }
    }

    public static boolean holds(Player player, BlockState state) {
        return player.getMainHandItem().getItem() instanceof BlockItem main && main.getBlock() == state.getBlock()
                || player.getOffhandItem().getItem() instanceof BlockItem off && off.getBlock() == state.getBlock();
    }

    public static PreviewResult judge(ServerLevel level, PreviewRequest request) {
        Structures.Risk risk = Structures.preview(level, request.pos(), request.state());
        return new PreviewResult(request, risk == Structures.Risk.STRAINED, risk == Structures.Risk.BREAKS);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % UPDATE_TICKS != 0) {
            return;
        }
        Watch watch = WATCHES.get(player.getUUID());
        if (watch == null || watch.seen == Structures.changes()) {
            return;
        }
        PreviewRequest request = watch.request;
        double range = player.blockInteractionRange() + RANGE_MARGIN;
        if (!holds(player, request.state()) || !player.level().isLoaded(request.pos())
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(request.pos())) > range * range) {
            WATCHES.remove(player.getUUID());
            return;
        }
        watch.seen = Structures.changes();
        PacketDistributor.sendToPlayer(player, judge(player.level(), request));
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WATCHES.clear();
    }
}
