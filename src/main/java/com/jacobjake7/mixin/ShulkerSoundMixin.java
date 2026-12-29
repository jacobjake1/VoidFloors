package com.jacobjake7.mixin;

import com.jacobjake7.horizontalportals;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Shulker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Shulker.class)
public abstract class ShulkerSoundMixin {
    @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
    private void muteAmbientSound(CallbackInfoReturnable<SoundEvent> cir) {
        Shulker shulker = (Shulker) (Object) this;
        if (horizontalportals.isPortalShulker(shulker.getUUID())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void muteHurtSound(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        Shulker shulker = (Shulker) (Object) this;
        if (horizontalportals.isPortalShulker(shulker.getUUID())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void muteDeathSound(CallbackInfoReturnable<SoundEvent> cir) {
        Shulker shulker = (Shulker) (Object) this;
        if (horizontalportals.isPortalShulker(shulker.getUUID())) {
            cir.setReturnValue(null);
        }
    }
}
