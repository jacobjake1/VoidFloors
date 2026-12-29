package com.jacobjake7.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TheEndGatewayBlockEntity.class)
public class ShulkerOptimizeMixin {
    @Inject(method = "portalTick", at = @At("HEAD"), cancellable = true)
    private static void stopTicking(Level world, BlockPos pos, BlockState state, TheEndGatewayBlockEntity blockEntity, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "isSpawning", at = @At("HEAD"), cancellable = true)
    private void hideBeamLogic(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
