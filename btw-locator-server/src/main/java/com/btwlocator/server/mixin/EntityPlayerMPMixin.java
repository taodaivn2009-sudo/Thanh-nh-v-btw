package com.btwlocator.server.mixin;

import com.btwlocator.server.ServerLocatorManager;
import net.minecraft.src.DamageSource;
import net.minecraft.src.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Triggers immediate locator sync when a player dies or travels between dimensions.
 */
@Mixin(EntityPlayerMP.class)
public abstract class EntityPlayerMPMixin {
    @Inject(method = "onDeath", at = @At("TAIL"))
    private void btwLocator$onDeath(DamageSource damageSource, CallbackInfo ci) {
        ServerLocatorManager.onPlayerStateChanged((EntityPlayerMP) (Object) this);
    }

    @Inject(method = "travelToDimension", at = @At("TAIL"))
    private void btwLocator$onTravelToDimension(int dimension, CallbackInfo ci) {
        ServerLocatorManager.onPlayerStateChanged((EntityPlayerMP) (Object) this);
    }
}
