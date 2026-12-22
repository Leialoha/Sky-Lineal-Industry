package dev.leialoha.mods.sli.hook;

import dev.leialoha.mods.sli.registry.SliData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class TetheringCableItem extends Item {
    public TetheringCableItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Optional<SkyHookBlockEntity> hook = SkyHooks.hook(level, pos);
        if (hook.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        return attach(player, stack, pos) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    public static boolean attach(ServerPlayer player, ItemStack stack, BlockPos pos) {
        Level level = player.level();
        Optional<SkyHookBlockEntity> hook = SkyHooks.hook(level, pos);
        if (hook.isEmpty()) {
            return false;
        }
        GlobalPos start = stack.get(SliData.CABLE_START.get());
        if (start == null) {
            if (hook.get().tier().links() == 0) {
                SkyHooks.tell(player, "sli.cable.copper");
                return false;
            }
            if (hook.get().full()) {
                SkyHooks.tell(player, "sli.cable.full");
                return false;
            }
            stack.set(SliData.CABLE_START.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            SkyHooks.tell(player, "sli.cable.started");
            return true;
        }
        if (start.pos().equals(pos) && start.dimension() == level.dimension()) {
            stack.remove(SliData.CABLE_START.get());
            SkyHooks.tell(player, "sli.cable.cancelled");
            return true;
        }
        if (start.dimension() != level.dimension()) {
            stack.remove(SliData.CABLE_START.get());
            SkyHooks.tell(player, "sli.cable.other_dimension");
            return false;
        }
        SkyHooks.Link result = SkyHooks.link(level, start.pos(), pos);
        switch (result) {
            case LINKED -> {
                stack.remove(SliData.CABLE_START.get());
                stack.consume(1, player);
                //? if >=26.4 {
                /*level.playSound(null, pos, SoundEvents.CHAIN.placeSound().orElseThrow(), SoundSource.BLOCKS, 1.0F, 1.0F);
                *///?} else {
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
                //?}
                SkyHooks.tell(player, "sli.cable.linked");
                return true;
            }
            case MISSING -> {
                stack.remove(SliData.CABLE_START.get());
                SkyHooks.tell(player, "sli.cable.missing");
            }
            case COPPER -> SkyHooks.tell(player, "sli.cable.copper");
            case ALREADY -> SkyHooks.tell(player, "sli.cable.already");
            case FULL -> SkyHooks.tell(player, "sli.cable.full");
            case TOO_FAR -> SkyHooks.tell(player, "sli.cable.too_far",
                    SkyHooks.span(SkyHooks.hook(level, start.pos()).orElseThrow(), hook.get()));
            case BLOCKED -> SkyHooks.tell(player, "sli.cable.blocked");
        }
        return false;
    }
}
