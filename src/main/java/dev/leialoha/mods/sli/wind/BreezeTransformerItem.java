package dev.leialoha.mods.sli.wind;

import dev.leialoha.mods.sli.machine.SkyMachineBlock;
import dev.leialoha.mods.sli.registry.SliBlocks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;

public final class BreezeTransformerItem extends BlockItem {
    public BreezeTransformerItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static ItemStack stack(boolean filled) {
        ItemStack stack = new ItemStack(SliBlocks.BREEZE_TRANSFORMER.get());
        if (filled) {
            fill(stack);
        }
        return stack;
    }

    private static void fill(ItemStack stack) {
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SkyMachineBlock.RUNNING, true));
    }

    public static boolean filled(ItemStack stack) {
        return Boolean.TRUE.equals(stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(SkyMachineBlock.RUNNING));
    }

    @Override
    public Component getName(ItemStack stack) {
        return filled(stack) ? super.getName(stack) : Component.translatable("item.sli.empty_breeze_transformer");
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Breeze) || !target.isAlive() || filled(stack)) {
            return InteractionResult.PASS;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BREEZE_INHALE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.GUST, target.getX(), target.getY(0.5), target.getZ(), 3, 0.3, 0.4, 0.3, 0.0);
        target.discard();
        if (stack.getCount() == 1 && !player.hasInfiniteMaterials()) {
            fill(stack);
            return InteractionResult.SUCCESS_SERVER;
        }
        stack.consume(1, player);
        ItemStack caught = stack(true);
        if (!player.getInventory().add(caught)) {
            level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), caught));
        }
        return InteractionResult.SUCCESS_SERVER;
    }
}
