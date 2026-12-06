package com.btwlocator.server.mixin;

import com.btwlocator.server.ServerLocatorManager;
import com.btwlocator.server.ServerProtocol;
import net.minecraft.src.EntityPlayerMP;
import net.minecraft.src.NetServerHandler;
import net.minecraft.src.Packet250CustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts incoming BTWLoc|Hello custom payload packets to strictly opt-in
 * clients that have btw-locator-client installed.
 */
@Mixin(NetServerHandler.class)
public abstract class NetServerHandlerMixin {
    @Shadow
    public EntityPlayerMP playerEntity;

    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true)
    private void btwLocator$handleCustomPayload(Packet250CustomPayload packet, CallbackInfo ci) {
        if (packet == null || packet.channel == null) {
            return;
        }
        if (ServerProtocol.CHANNEL_HELLO.equals(packet.channel)) {
            ServerLocatorManager.handleHello(this.playerEntity, packet.data);
            ci.cancel();
        }
    }
}
