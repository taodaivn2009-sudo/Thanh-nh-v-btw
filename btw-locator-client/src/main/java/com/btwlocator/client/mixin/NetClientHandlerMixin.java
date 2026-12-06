package com.btwlocator.client.mixin;

import com.btwlocator.client.ClientLocatorState;
import com.btwlocator.client.ClientProtocol;
import net.minecraft.src.NetClientHandler;
import net.minecraft.src.Packet;
import net.minecraft.src.Packet1Login;
import net.minecraft.src.Packet250CustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Handles opt-in network communication on the client:
 * - Sends BTWLoc|Hello immediately after login (NetClientHandler.handleLogin).
 * - Receives BTWLoc|Names and BTWLoc|Sync from servers running btw-locator-server.
 * - Clears server targets cleanly on disconnect/cleanup (Waypoints continue working locally).
 */
@Mixin(NetClientHandler.class)
public abstract class NetClientHandlerMixin {
    @Shadow
    public abstract void addToSendQueue(Packet par1Packet);

    @Inject(method = "handleLogin", at = @At("TAIL"))
    private void btwLocator$onHandleLogin(Packet1Login packet, CallbackInfo ci) {
        ClientLocatorState.clearServerData();
        this.addToSendQueue(ClientProtocol.createHelloPacket());
    }

    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true)
    private void btwLocator$onHandleCustomPayload(Packet250CustomPayload packet, CallbackInfo ci) {
        if (packet == null || packet.channel == null) {
            return;
        }
        if (ClientProtocol.CHANNEL_NAMES.equals(packet.channel)) {
            ClientLocatorState.updateNames(ClientProtocol.readNamesPacket(packet.data));
            ci.cancel();
        } else if (ClientProtocol.CHANNEL_SYNC.equals(packet.channel)) {
            ClientLocatorState.updateTargets(ClientProtocol.readSyncPacket(packet.data));
            ci.cancel();
        }
    }

    @Inject(method = "cleanup", at = @At("HEAD"))
    private void btwLocator$onCleanup(CallbackInfo ci) {
        ClientLocatorState.clearServerData();
    }

    @Inject(method = "disconnect", at = @At("HEAD"))
    private void btwLocator$onDisconnect(CallbackInfo ci) {
        ClientLocatorState.clearServerData();
    }
}
