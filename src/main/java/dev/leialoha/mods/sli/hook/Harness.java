package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.compat.CuriosSlots;
import dev.leialoha.mods.sli.registry.SliData;
import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Harness {
    public static final float ROPE_PER = 2.5F;
    public static final int MAX_ROPES = 8;

    private Harness() {
    }

    public static ItemStack worn(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(SliItems.HARNESS.get())) {
            return chest;
        }
        return CuriosSlots.find(player, SliItems.HARNESS.get());
    }

    public static int ropes(ItemStack harness) {
        return Math.clamp(harness.getOrDefault(SliData.ROPES.get(), 0), 0, MAX_ROPES);
    }

    public static float length(int ropes) {
        return Math.clamp(ropes, 0, MAX_ROPES) * ROPE_PER;
    }

    public static float length(Player player) {
        return length(ropes(worn(player)));
    }

    public static boolean setRopes(Player player, int ropes) {
        int count = Math.clamp(ropes, 0, MAX_ROPES);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(SliItems.HARNESS.get())) {
            chest.set(SliData.ROPES.get(), count);
            return true;
        }
        ItemStack worn = CuriosSlots.find(player, SliItems.HARNESS.get());
        if (worn.isEmpty()) {
            return false;
        }
        ItemStack updated = worn.copy();
        updated.set(SliData.ROPES.get(), count);
        return CuriosSlots.replace(player, SliItems.HARNESS.get(), updated);
    }

    public static String format(float length) {
        return length == Math.floor(length) ? Integer.toString((int) length) : Float.toString(length);
    }
}
