package dev.leialoha.mods.sli.flight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SkyFlight {
    public static final Identifier LAUNCH = SkyLinealIndustry.id("launch");

    private SkyFlight() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(SkyFlight::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(LiftPayload.TYPE, LiftPayload.STREAM_CODEC, (payload, context) -> rise(context.player(), payload.speed()));
    }

    private static void rise(Player player, double speed) {
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, speed, motion.z);
    }

    public static void lift(ServerPlayer player, double speed) {
        rise(player, speed);
        if (player.connection.hasChannel(LiftPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new LiftPayload(speed));
        }
    }

    public static boolean has(Player player, Identifier source) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        return flight != null && flight.hasModifier(source);
    }

    public static void grant(Player player, Identifier source) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null && !flight.hasModifier(source)) {
            flight.addTransientModifier(new AttributeModifier(source, 1.0, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static void revoke(Player player, Identifier source) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null && flight.hasModifier(source)) {
            flight.removeModifier(source);
            if (player.getAbilities().flying && !player.mayFly()) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }
}
