package dev.leialoha.mods.sli.bottle;

import dev.leialoha.mods.sli.SliServerConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class BottleRocketItem extends Item {
    private static final double LAUNCH_ABOVE_HEAD = 0.4;

    public BottleRocketItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel serverLevel) {
            Vec3 from = new Vec3(player.getX(), player.getEyeY() + LAUNCH_ABOVE_HEAD, player.getZ());
            BottleRocketEntity.launch(serverLevel, player.getUUID(), from, SliServerConfig.skyHeight());
            serverLevel.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0F, 1.0F);
            player.getItemInHand(hand).consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
