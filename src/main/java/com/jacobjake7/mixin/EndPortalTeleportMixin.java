package com.jacobjake7.mixin;

import com.jacobjake7.horizontalportals;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndPortalBlock.class)
public class EndPortalTeleportMixin {
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void interceptTeleport(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier handler, boolean powered, CallbackInfo ci) {
        if (world instanceof ServerLevel serverWorld && horizontalportals.isTrackedPortalBlock(serverWorld, pos)) {
            ci.cancel();
        }
    }
}
