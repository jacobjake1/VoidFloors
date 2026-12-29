package com.jacobjake7.mixin;

import com.jacobjake7.horizontalportals;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public class Spawnpreventiomixin {
    @Inject(method = "isValidSpawn", at = @At("HEAD"), cancellable = true)
    private void stopPortalFloorSpawning(BlockGetter world, BlockPos pos, EntityType<?> type, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof ServerLevel serverWorld && horizontalportals.isPortalFloorBlock(serverWorld, pos)) {
            cir.setReturnValue(false);
        }
    }
}
