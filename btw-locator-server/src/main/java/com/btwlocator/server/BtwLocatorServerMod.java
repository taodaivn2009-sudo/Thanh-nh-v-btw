package com.btwlocator.server;

import net.fabricmc.api.ModInitializer;

/**
 * Entrypoint for btw-locator-server.
 * Self-contained server module (environment "*") supporting Dedicated Servers
 * and Integrated Servers (Open to LAN) without requiring the client JAR.
 */
public class BtwLocatorServerMod implements ModInitializer {
    public static final String MOD_ID = "btw-locator-server";

    @Override
    public void onInitialize() {
        System.out.println("[BTW-Locator-Server] Initialized opt-in Player Locator Bar server module (protocol v"
                + ServerProtocol.PROTOCOL_VERSION + ").");
    }
}
