package com.btwlocator.server.mixin;

import com.btwlocator.server.ServerLocatorManager;
import net.minecraft.src.EntityPlayerMP;
import net.minecraft.src.ServerConfigurationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps BTWLoc|Names and subscribed player lists synchronized on player join,
 * leave, dimension transfer, and full server disconnect.
 */
@Mixin(ServerConfigurationManager.class)
public abstract class ServerConfigurationManagerMixin {
    @Inject(method = "playerLoggedIn", at = @At("TAIL"))
    private void btwLocator$onPlayerLoggedIn(EntityPlayerMP player, CallbackInfo ci) {
        ServerLocatorManager.onPlayerLoggedIn(player);
    }

    @Inject(method = "playerLoggedOut", at = @At("HEAD"))
    private void btwLocator$onPlayerLoggedOut(EntityPlayerMP player, CallbackInfo ci) {
        ServerLocatorManager.onPlayerLoggedOut(player);
    }

    @Inject(method = "transferPlayerToDimension", at = @At("TAIL"))
    private void btwLocator$onTransferPlayerToDimension(EntityPlayerMP player, int targetDim, CallbackInfo ci) {
        ServerLocatorManager.onPlayerStateChanged(player);
    }

    @Inject(method = "removeAllPlayers", at = @At("HEAD"))
    private void btwLocator$onRemoveAllPlayers(CallbackInfo ci) {
        ServerLocatorManager.reset();
    }
}
