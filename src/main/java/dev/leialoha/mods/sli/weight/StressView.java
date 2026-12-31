package dev.leialoha.mods.sli.weight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class StressView {
    public static final int LEVELS = 5;
    static final int MAX_BLOCKS = 2048;
    private static final int RADIUS = 12;
    private static final int HEIGHT = 8;
    private static final int UPDATE_TICKS = 20;

    private StressView() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(StressView::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(StressPayload.TYPE, StressPayload.STREAM_CODEC);
    }

    public static boolean using(Player player) {
        return player.getMainHandItem().is(Items.SPYGLASS) || player.getOffhandItem().is(Items.SPYGLASS);
    }

    public static StressPayload around(ServerLevel level, ServerPlayer player) {
        List<StressPayload.Entry> entries = Structures.stress(level, player.blockPosition(), RADIUS, HEIGHT, LEVELS).entrySet().stream()
                .limit(MAX_BLOCKS)
                .map(entry -> new StressPayload.Entry(entry.getKey(), entry.getValue()))
                .toList();
        return new StressPayload(entries);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % UPDATE_TICKS == 0 && using(player)) {
            PacketDistributor.sendToPlayer(player, around(player.level(), player));
        }
    }
}
