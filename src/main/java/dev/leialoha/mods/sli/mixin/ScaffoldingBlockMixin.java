package dev.leialoha.mods.sli.mixin;

import dev.leialoha.mods.sli.platform.CloudGround;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ScaffoldingBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ScaffoldingBlock.class)
abstract class ScaffoldingBlockMixin {
    @Inject(method = "getDistance", at = @At("HEAD"), cancellable = true)
    private static void sli$groundOnClouds(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (level instanceof Level real && CloudGround.supports(real, pos)) {
            cir.setReturnValue(0);
        }
    }
}
