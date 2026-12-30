package dev.leialoha.mods.sli.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.leialoha.mods.sli.island.Islands;
import dev.leialoha.mods.sli.island.SavedIsland;
import dev.leialoha.mods.sli.platform.CloudGround;
import dev.leialoha.mods.sli.weight.CloudGravity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class FallingBlockEntityMixin {
    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FallingBlock;isFree(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sli$landOnClouds(BlockState below, Operation<Boolean> original) {
        FallingBlockEntity self = (FallingBlockEntity) (Object) this;
        return original.call(below)
                && (CloudGravity.isSinking(self) || !CloudGround.supports(self.level(), self.blockPosition()));
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity sli$dropWithContents(FallingBlockEntity self, ServerLevel level, ItemLike item, Operation<ItemEntity> original) {
        if (self.blockData == null || !self.blockData.contains("id")) {
            return original.call(self, level, item);
        }
        Islands.dropAsItem(level, new SavedIsland.Entry(BlockPos.ZERO, self.getBlockState(), self.blockData), self.blockPosition());
        return null;
    }
}
