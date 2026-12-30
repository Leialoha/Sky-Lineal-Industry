package dev.leialoha.mods.sli.access;

import dev.leialoha.mods.sli.SkyLinealIndustry;
import dev.leialoha.mods.sli.balloon.BalloonEntity;
import dev.leialoha.mods.sli.platform.CloudCellPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

@EventBusSubscriber(modid = SkyLinealIndustry.MOD_ID)
public final class CloudProtection {
    public static final TagKey<Block> GUEST_USABLE = TagKey.create(Registries.BLOCK, SkyLinealIndustry.id("guest_usable"));

    private CloudProtection() {
    }

    private static boolean denied(Player player, BlockPos pos) {
        return !CloudAccess.at(player, pos).allows(Access.BUILD);
    }

    private static void tell(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("sli.access.denied"));
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (denied(event.getPlayer(), event.getPos())) {
            event.setCanceled(true);
            event.setNotifyClient(true);
        }
    }

    @SubscribeEvent
    static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (denied(event.getEntity(), event.getPos())) {
            event.setCanceled(true);
            tell(event.getEntity());
        }
    }

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        BlockPos pos = event.getPos();
        Access access = CloudAccess.at(player, pos);
        BlockPos beside = pos.relative(event.getHitVec().getDirection());
        if (access.allows(Access.BUILD)) {
            if (denied(player, beside)) {
                event.setUseItem(TriState.FALSE);
            }
            return;
        }
        event.setUseItem(TriState.FALSE);
        if (access == Access.VISIT && event.getLevel().getBlockState(pos).is(GUEST_USABLE)) {
            event.setUseBlock(TriState.TRUE);
            return;
        }
        event.setUseBlock(TriState.FALSE);
        tell(player);
    }

    @SubscribeEvent
    static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Item item = event.getItemStack().getItem();
        if (!(item instanceof BucketItem || item instanceof BoatItem || item instanceof SpawnEggItem)) {
            return;
        }
        Player player = event.getEntity();
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, true);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && (denied(player, block.getBlockPos()) || denied(player, block.getBlockPos().relative(block.getDirection())))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            tell(player);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && denied(player, event.getPos())) {
            event.setCanceled(true);
            tell(player);
        }
    }

    @SubscribeEvent
    static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof Player player && denied(player, event.getPos())) {
            event.setCanceled(true);
        }
    }

    private static boolean guarded(Player player, Entity target) {
        if (target instanceof Player || target instanceof BalloonEntity) {
            return false;
        }
        if (target instanceof CloudCellPart part) {
            return !CloudAccess.of(player, part.getParent()).allows(Access.BUILD);
        }
        return denied(player, target.blockPosition());
    }

    @SubscribeEvent
    static void onInteractEntity(PlayerInteractEvent.EntityInteract event) {
        if (guarded(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            tell(event.getEntity());
        }
    }

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!(event.getTarget() instanceof Enemy) && guarded(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            tell(event.getEntity());
        }
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypes.IN_WALL) && event.getEntity() instanceof Player player
                && CloudAccess.at(player, BlockPos.containing(player.getEyePosition())) == Access.NONE) {
            event.setCanceled(true);
        }
    }
}
