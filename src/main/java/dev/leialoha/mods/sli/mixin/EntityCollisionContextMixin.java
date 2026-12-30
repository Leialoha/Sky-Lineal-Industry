package dev.leialoha.mods.sli.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.leialoha.mods.sli.access.CloudAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityCollisionContext.class)
abstract class EntityCollisionContextMixin {
    @Shadow
    @Final
    private @Nullable Entity entity;

    @ModifyReturnValue(method = "getCollisionShape", at = @At("RETURN"))
    private VoxelShape sli$letStrangersFall(VoxelShape shape, BlockState state, CollisionGetter level, BlockPos pos) {
        return this.entity instanceof Player player && CloudAccess.fallsThrough(player, pos, shape) ? Shapes.empty() : shape;
    }
}
