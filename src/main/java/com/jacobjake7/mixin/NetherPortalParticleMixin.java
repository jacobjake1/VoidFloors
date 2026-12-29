package com.jacobjake7.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetherPortalBlock.class)
public class NetherPortalParticleMixin {
    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
    private void reduceParticles(BlockState state, Level world, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (random.nextFloat() > 0.25f) {
            ci.cancel();
        }
    }
}
