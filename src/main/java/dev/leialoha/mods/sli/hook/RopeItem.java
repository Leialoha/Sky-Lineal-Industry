package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.registry.SliItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class RopeItem extends Item {
    public RopeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            apply(serverPlayer, player.getItemInHand(hand), player.isSecondaryUseActive());
        }
        return SkyHooks.wearingHarness(player) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    public static boolean apply(ServerPlayer player, ItemStack rope, boolean takeOff) {
        if (!SkyHooks.wearingHarness(player)) {
            SkyHooks.tell(player, "sli.rope.no_harness");
            return false;
        }
        int ropes = Harness.ropes(Harness.worn(player));
        if (takeOff) {
            if (SkyHooks.clipped(player)) {
                SkyHooks.tell(player, "sli.rope.clipped");
                return false;
            }
            if (ropes == 0) {
                SkyHooks.tell(player, "sli.rope.empty");
                return false;
            }
            if (!Harness.setRopes(player, ropes - 1)) {
                return false;
            }
            ItemStack back = new ItemStack(SliItems.ROPE.get());
            if (!player.getInventory().add(back)) {
                player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), back));
            }
            SkyHooks.tell(player, "sli.rope.length", Harness.format(Harness.length(ropes - 1)));
            return true;
        }
        if (ropes >= Harness.MAX_ROPES) {
            SkyHooks.tell(player, "sli.rope.full");
            return false;
        }
        if (!Harness.setRopes(player, ropes + 1)) {
            return false;
        }
        rope.consume(1, player);
        SkyHooks.tell(player, "sli.rope.length", Harness.format(Harness.length(ropes + 1)));
        return true;
    }
}
