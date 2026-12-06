package com.btwlocator.server.mixin;

import com.btwlocator.server.ServerLocatorManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.src.CrashReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the main MinecraftServer tick loop to drive the 5-tick opt-in sync cycle
 * and resets server state on shutdown.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void btwLocator$onServerTick(CallbackInfo ci) {
        ServerLocatorManager.onServerTick((MinecraftServer) (Object) this);
    }

    @Inject(method = "finalTick", at = @At("HEAD"))
    private void btwLocator$onFinalTick(CrashReport report, CallbackInfo ci) {
        ServerLocatorManager.reset();
    }
}
