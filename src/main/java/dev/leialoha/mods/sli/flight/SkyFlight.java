package dev.leialoha.mods.sli.flight;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForgeMod;

public final class SkyFlight {
    public static final Identifier LAUNCH = SkyLinealIndustry.id("launch");
    public static final Identifier TETHER = SkyLinealIndustry.id("tether");

    private SkyFlight() {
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
