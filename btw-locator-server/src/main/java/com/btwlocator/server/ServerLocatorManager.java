package com.btwlocator.server;

import net.minecraft.server.MinecraftServer;
import net.minecraft.src.EntityPlayerMP;
import net.minecraft.src.GameRules;
import net.minecraft.src.Packet250CustomPayload;
import net.minecraft.src.ServerConfigurationManager;
import net.minecraft.src.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core server-side coordinator for the opt-in Player Locator Bar.
 *
 * Strict Opt-In Guarantee:
 * - A player is added to {@link #subscribedPlayers} ONLY after sending a valid BTWLoc|Hello
 *   packet matching {@link ServerProtocol#PROTOCOL_VERSION}.
 * - Players without the client mod NEVER receive BTWLoc|Names or BTWLoc|Sync packets.
 * - Players are immediately purged on disconnect.
 */
public final class ServerLocatorManager {
    private static final Set<String> subscribedPlayers = new HashSet<String>();
    private static final Map<String, Short> usernameToId = new LinkedHashMap<String, Short>();
    private static final Map<Short, String> idToUsername = new LinkedHashMap<Short, String>();
    private static final Map<String, Integer> lastKnownDimensions = new HashMap<String, Integer>();

    private static short nextPlayerId = 1;
    private static int tickCounter = 0;
    private static boolean gameruleWasEnabled = true;
    private static boolean immediateSyncRequested = false;

    private ServerLocatorManager() {
    }

    private static String getPlayerName(EntityPlayerMP player) {
        return player == null ? null : player.getCommandSenderName();
    }

    /**
     * Handles incoming BTWLoc|Hello handshake from a client.
     * Opts the player into receiving locator packets and sends them the current name table
     * plus an immediate location sync.
     */
    public static void handleHello(EntityPlayerMP player, byte[] data) {
        String username = getPlayerName(player);
        if (username == null) {
            return;
        }
        int clientVersion = ServerProtocol.readHelloVersion(data);
        if (clientVersion != ServerProtocol.PROTOCOL_VERSION) {
            return;
        }

        ensurePlayerId(username);
        subscribedPlayers.add(username);
        lastKnownDimensions.put(username, player.dimension);

        // Send full playerId <-> username table to the newly subscribed client
        sendNamesToPlayer(player);

        // Trigger immediate position sync on next tick (or right away if server is active)
        immediateSyncRequested = true;
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            if (!isLocatorBarEnabled(server)) {
                sendPacketSafe(player, ServerProtocol.createEmptySyncPacket());
            } else {
                syncSingleObserver(server, player);
            }
        }
    }

    /**
     * Called when any player logs into the server (with or without client mod).
     * Registers their playerId and broadcasts updated BTWLoc|Names ONLY to subscribed clients.
     */
    public static void onPlayerLoggedIn(EntityPlayerMP player) {
        String username = getPlayerName(player);
        if (username == null) {
            return;
        }
        ensurePlayerId(username);
        lastKnownDimensions.put(username, player.dimension);
        broadcastNamesToSubscribed(MinecraftServer.getServer());
        immediateSyncRequested = true;
    }

    /**
     * Called when any player logs out of the server.
     * Immediately purges them from subscribedPlayers and id mappings, broadcasts updated
     * BTWLoc|Names to remaining subscribed clients, and forces an immediate Sync refresh.
     */
    public static void onPlayerLoggedOut(EntityPlayerMP player) {
        String username = getPlayerName(player);
        if (username == null) {
            return;
        }
        subscribedPlayers.remove(username);
        lastKnownDimensions.remove(username);
        Short removedId = usernameToId.remove(username);
        if (removedId != null) {
            idToUsername.remove(removedId);
        }
        MinecraftServer server = MinecraftServer.getServer();
        broadcastNamesToSubscribed(server);
        immediateSyncRequested = true;
        if (server != null) {
            performSync(server);
        }
    }

    /**
     * Called immediately when a player dies or changes dimensions (Overworld <-> Nether <-> End).
     */
    public static void onPlayerStateChanged(EntityPlayerMP player) {
        String username = getPlayerName(player);
        if (username != null) {
            lastKnownDimensions.put(username, player.dimension);
        }
        immediateSyncRequested = true;
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null && !subscribedPlayers.isEmpty()) {
            performSync(server);
        }
    }

    /**
     * Main server tick hook. Runs periodic sync every 5 ticks (4 times/sec)
     * and responds immediately to gamerule toggles, deaths, or dimension switches.
     */
    public static void onServerTick(MinecraftServer server) {
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }

        // Prune any stale subscribed usernames no longer online
        pruneDisconnected(server);

        if (subscribedPlayers.isEmpty()) {
            tickCounter = 0;
            immediateSyncRequested = false;
            return;
        }

        boolean enabled = isLocatorBarEnabled(server);
        if (!enabled) {
            if (gameruleWasEnabled) {
                gameruleWasEnabled = false;
                broadcastEmptySyncToSubscribed(server);
            }
            tickCounter = 0;
            immediateSyncRequested = false;
            return;
        }

        if (!gameruleWasEnabled) {
            gameruleWasEnabled = true;
            immediateSyncRequested = true;
        }

        // Detect any dimension switch that bypassed transferPlayerToDimension (e.g. End respawn)
        if (detectDimensionChanges(server)) {
            immediateSyncRequested = true;
        }

        tickCounter++;
        if (immediateSyncRequested || tickCounter >= ServerProtocol.SYNC_INTERVAL_TICKS) {
            tickCounter = 0;
            immediateSyncRequested = false;
            performSync(server);
        }
    }

    /**
     * Clears all server-side state on shutdown / world unload.
     */
    public static void reset() {
        subscribedPlayers.clear();
        usernameToId.clear();
        idToUsername.clear();
        lastKnownDimensions.clear();
        nextPlayerId = 1;
        tickCounter = 0;
        gameruleWasEnabled = true;
        immediateSyncRequested = false;
    }

    private static short ensurePlayerId(String username) {
        Short existing = usernameToId.get(username);
        if (existing != null) {
            return existing;
        }
        short assigned = allocateNextId();
        usernameToId.put(username, assigned);
        idToUsername.put(assigned, username);
        return assigned;
    }

    private static short allocateNextId() {
        int guard = 0;
        while (guard < 65536) {
            short candidate = nextPlayerId++;
            if (candidate == 0) {
                candidate = nextPlayerId++;
            }
            if (!idToUsername.containsKey(candidate)) {
                return candidate;
            }
            guard++;
        }
        return 1;
    }

    private static boolean isLocatorBarEnabled(MinecraftServer server) {
        if (server.worldServers == null || server.worldServers.length == 0) {
            return true;
        }
        WorldServer overworld = server.worldServers[0];
        if (overworld == null) {
            return true;
        }
        GameRules rules = overworld.getGameRules();
        if (rules == null || !rules.hasRule(ServerProtocol.GAMERULE_LOCATOR_BAR)) {
            return true;
        }
        return rules.getGameRuleBooleanValue(ServerProtocol.GAMERULE_LOCATOR_BAR);
    }

    @SuppressWarnings("unchecked")
    private static List<EntityPlayerMP> getOnlinePlayers(MinecraftServer server) {
        ServerConfigurationManager scm = server.getConfigurationManager();
        if (scm == null || scm.playerEntityList == null) {
            return new ArrayList<EntityPlayerMP>();
        }
        return new ArrayList<EntityPlayerMP>((List<EntityPlayerMP>) scm.playerEntityList);
    }

    private static void pruneDisconnected(MinecraftServer server) {
        List<EntityPlayerMP> online = getOnlinePlayers(server);
        Set<String> onlineNames = new HashSet<String>(online.size());
        for (EntityPlayerMP p : online) {
            String name = getPlayerName(p);
            if (name != null) {
                onlineNames.add(name);
                ensurePlayerId(name);
            }
        }

        boolean removedAny = false;
        Iterator<String> subIt = subscribedPlayers.iterator();
        while (subIt.hasNext()) {
            String name = subIt.next();
            if (!onlineNames.contains(name)) {
                subIt.remove();
                lastKnownDimensions.remove(name);
                removedAny = true;
            }
        }

        Iterator<Map.Entry<String, Short>> idIt = usernameToId.entrySet().iterator();
        while (idIt.hasNext()) {
            Map.Entry<String, Short> entry = idIt.next();
            if (!onlineNames.contains(entry.getKey())) {
                idToUsername.remove(entry.getValue());
                idIt.remove();
                removedAny = true;
            }
        }

        if (removedAny && !subscribedPlayers.isEmpty()) {
            broadcastNamesToSubscribed(server);
        }
    }

    private static boolean detectDimensionChanges(MinecraftServer server) {
        boolean changed = false;
        for (EntityPlayerMP p : getOnlinePlayers(server)) {
            String name = getPlayerName(p);
            if (name == null) {
                continue;
            }
            Integer prevDim = lastKnownDimensions.get(name);
            if (prevDim == null || prevDim.intValue() != p.dimension) {
                lastKnownDimensions.put(name, p.dimension);
                changed = true;
            }
        }
        return changed;
    }

    private static void performSync(MinecraftServer server) {
        if (!isLocatorBarEnabled(server)) {
            broadcastEmptySyncToSubscribed(server);
            return;
        }

        List<EntityPlayerMP> online = getOnlinePlayers(server);
        for (EntityPlayerMP observer : online) {
            String obsName = getPlayerName(observer);
            if (obsName == null || !subscribedPlayers.contains(obsName)) {
                continue;
            }
            syncSingleObserverWithList(observer, online);
        }
    }

    private static void syncSingleObserver(MinecraftServer server, EntityPlayerMP observer) {
        String obsName = getPlayerName(observer);
        if (obsName == null || !subscribedPlayers.contains(obsName)) {
            return;
        }
        syncSingleObserverWithList(observer, getOnlinePlayers(server));
    }

    private static void syncSingleObserverWithList(EntityPlayerMP observer, List<EntityPlayerMP> online) {
        if (!observer.isEntityAlive()) {
            sendPacketSafe(observer, ServerProtocol.createEmptySyncPacket());
            return;
        }

        List<ServerProtocol.SyncEntry> entries = new ArrayList<ServerProtocol.SyncEntry>();
        for (EntityPlayerMP target : online) {
            if (!PlayerVisibilityFilter.isTargetVisibleTo(observer, target)) {
                continue;
            }
            String targetName = getPlayerName(target);
            if (targetName == null) {
                continue;
            }
            short targetId = ensurePlayerId(targetName);
            double dx = target.posX - observer.posX;
            double dy = target.posY - observer.posY;
            double dz = target.posZ - observer.posZ;

            float azimuth = ServerProtocol.computeAzimuth(dx, dz);
            byte tier = ServerProtocol.computeDistanceTier(dx, dy, dz);
            byte vertical = ServerProtocol.computeVerticalState(dx, dy, dz);

            entries.add(new ServerProtocol.SyncEntry(targetId, azimuth, tier, vertical));
        }

        Packet250CustomPayload packet = entries.isEmpty()
                ? ServerProtocol.createEmptySyncPacket()
                : ServerProtocol.createSyncPacket(entries);
        sendPacketSafe(observer, packet);
    }

    private static void broadcastNamesToSubscribed(MinecraftServer server) {
        if (server == null || subscribedPlayers.isEmpty()) {
            return;
        }
        Packet250CustomPayload namesPacket = ServerProtocol.createNamesPacket(idToUsername);
        for (EntityPlayerMP player : getOnlinePlayers(server)) {
            String name = getPlayerName(player);
            if (name != null && subscribedPlayers.contains(name)) {
                sendPacketSafe(player, namesPacket);
            }
        }
    }

    private static void sendNamesToPlayer(EntityPlayerMP player) {
        String name = getPlayerName(player);
        if (name == null || !subscribedPlayers.contains(name)) {
            return;
        }
        Packet250CustomPayload namesPacket = ServerProtocol.createNamesPacket(idToUsername);
        sendPacketSafe(player, namesPacket);
    }

    private static void broadcastEmptySyncToSubscribed(MinecraftServer server) {
        if (server == null || subscribedPlayers.isEmpty()) {
            return;
        }
        Packet250CustomPayload emptyPacket = ServerProtocol.createEmptySyncPacket();
        for (EntityPlayerMP player : getOnlinePlayers(server)) {
            String name = getPlayerName(player);
            if (name != null && subscribedPlayers.contains(name)) {
                sendPacketSafe(player, emptyPacket);
            }
        }
    }

    private static void sendPacketSafe(EntityPlayerMP player, Packet250CustomPayload packet) {
        if (player == null || player.playerNetServerHandler == null || packet == null) {
            return;
        }
        player.playerNetServerHandler.sendPacket(packet);
    }
}
