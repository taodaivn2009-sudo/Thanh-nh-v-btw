package com.btwlocator.client;

import net.fabricmc.api.ClientModInitializer;

/**
 * Entrypoint for btw-locator-client.
 * Completely independent from btw-locator-server so clients work seamlessly
 * in Singleplayer, on servers without the server mod (Waypoints only),
 * and on servers with btw-locator-server (Waypoints + Live Player Skin Heads).
 */
public class BtwLocatorClientMod implements ClientModInitializer {
    public static final String MOD_ID = "btw-locator-client";

    @Override
    public void onInitializeClient() {
        System.out.println("[BTW-Locator-Client] Initialized Player Locator Bar + Waypoints client module (protocol v"
                + ClientProtocol.PROTOCOL_VERSION + ").");
    }
}
