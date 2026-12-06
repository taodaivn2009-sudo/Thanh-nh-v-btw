package com.btwlocator.client;

import com.btwlocator.client.mixin.MinecraftAccessor;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.src.IntegratedServer;
import net.minecraft.src.Minecraft;
import net.minecraft.src.ServerData;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Persistent JSON Waypoint manager separated per Singleplayer save folder
 * and per Multiplayer server IP under .minecraft/config/btw-locator/waypoints/.
 */
public final class WaypointManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type WAYPOINT_LIST_TYPE = new TypeToken<List<Waypoint>>() {}.getType();

    private static final List<Waypoint> waypoints = new ArrayList<Waypoint>();
    private static File activeFile = null;
    private static String activeWorldKey = null;

    private WaypointManager() {
    }

    /**
     * Loads waypoints for the currently entered Singleplayer world or Multiplayer server.
     * Clears in-memory cache if world is null (returned to main menu).
     */
    public static synchronized void onWorldChanged(Minecraft mc) {
        if (mc == null || mc.theWorld == null) {
            clearMemoryCache();
            return;
        }

        String worldKey = resolveWorldStorageKey(mc);
        if (worldKey == null) {
            clearMemoryCache();
            return;
        }
        if (worldKey.equals(activeWorldKey) && activeFile != null) {
            return;
        }

        activeWorldKey = worldKey;
        File dir = new File(mc.mcDataDir, "config/btw-locator/waypoints");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        activeFile = new File(dir, worldKey + ".json");
        loadFromDisk();
    }

    /**
     * Clears in-memory waypoint cache when disconnecting to the main menu.
     */
    public static synchronized void clearMemoryCache() {
        waypoints.clear();
        activeFile = null;
        activeWorldKey = null;
    }

    /**
     * Resolves a filesystem-safe unique filename key for the current world or server:
     * - Singleplayer: sp_<getIntegratedServer().getFolderName()>
     * - Multiplayer:  mp_<sanitized ServerData.serverIP>
     */
    public static String resolveWorldStorageKey(Minecraft mc) {
        if (mc == null) {
            return null;
        }
        if (mc.isSingleplayer()) {
            IntegratedServer integrated = mc.getIntegratedServer();
            if (integrated != null && integrated.getFolderName() != null) {
                return "sp_" + sanitizeFilename(integrated.getFolderName());
            }
            return "sp_local";
        }
        ServerData serverData = ((MinecraftAccessor) mc).btwLocator$getCurrentServerData();
        if (serverData != null && serverData.serverIP != null && !serverData.serverIP.isEmpty()) {
            return "mp_" + sanitizeFilename(serverData.serverIP);
        }
        return "mp_unknown";
    }

    /**
     * Replaces ':', '/', '\', and any other unsafe filename characters with '_'.
     */
    public static String sanitizeFilename(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "default";
        }
        String sanitized = raw.trim()
                .replace(':', '_')
                .replace('/', '_')
                .replace('\\', '_')
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        return sanitized.isEmpty() ? "default" : sanitized;
    }

    public static synchronized Waypoint addWaypoint(Minecraft mc, String name, double x, double y, double z,
                                                    int dimension, WaypointIconType iconType, int colorRGB) {
        if (activeFile == null) {
            onWorldChanged(mc);
        }
        String trimmed = (name == null || name.trim().isEmpty()) ? "Waypoint" : name.trim();
        Waypoint wp = new Waypoint(trimmed, x, y, z, dimension, iconType, colorRGB, true);
        waypoints.add(wp);
        saveToDisk();
        return wp;
    }

    public static synchronized void toggleVisibility(String waypointId) {
        if (waypointId == null) {
            return;
        }
        for (Waypoint wp : waypoints) {
            if (waypointId.equals(wp.id)) {
                wp.visible = !wp.visible;
                saveToDisk();
                return;
            }
        }
    }

    public static synchronized void deleteWaypoint(String waypointId) {
        if (waypointId == null) {
            return;
        }
        Iterator<Waypoint> it = waypoints.iterator();
        while (it.hasNext()) {
            Waypoint wp = it.next();
            if (waypointId.equals(wp.id)) {
                it.remove();
                saveToDisk();
                return;
            }
        }
    }

    public static synchronized List<Waypoint> getWaypointsForDimension(int dimension) {
        List<Waypoint> result = new ArrayList<Waypoint>();
        for (Waypoint wp : waypoints) {
            if (wp.dimension == dimension) {
                result.add(wp);
            }
        }
        return result;
    }

    public static synchronized List<Waypoint> getVisibleWaypointsForDimension(int dimension) {
        if (waypoints.isEmpty()) {
            return Collections.emptyList();
        }
        List<Waypoint> result = new ArrayList<Waypoint>();
        for (Waypoint wp : waypoints) {
            if (wp.dimension == dimension && wp.visible) {
                result.add(wp);
            }
        }
        return result;
    }

    public static synchronized boolean hasVisibleWaypointsInDimension(int dimension) {
        for (Waypoint wp : waypoints) {
            if (wp.dimension == dimension && wp.visible) {
                return true;
            }
        }
        return false;
    }

    private static void loadFromDisk() {
        waypoints.clear();
        if (activeFile == null || !activeFile.exists()) {
            return;
        }
        try (Reader reader = new InputStreamReader(new FileInputStream(activeFile), "UTF-8")) {
            List<Waypoint> loaded = GSON.fromJson(reader, WAYPOINT_LIST_TYPE);
            if (loaded != null) {
                for (Waypoint wp : loaded) {
                    if (wp != null) {
                        if (wp.id == null || wp.id.isEmpty()) {
                            wp.id = java.util.UUID.randomUUID().toString();
                        }
                        if (wp.name == null || wp.name.trim().isEmpty()) {
                            wp.name = "Waypoint";
                        }
                        if (wp.iconType == null) {
                            wp.iconType = WaypointIconType.HOUSE.getSerializedName();
                        }
                        waypoints.add(wp);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[BTW-Locator-Client] Failed to load waypoints from "
                    + activeFile.getAbsolutePath() + ": " + e.getMessage());
        }
    }

    private static void saveToDisk() {
        if (activeFile == null) {
            return;
        }
        File parent = activeFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(activeFile), "UTF-8")) {
            GSON.toJson(waypoints, WAYPOINT_LIST_TYPE, writer);
        } catch (Exception e) {
            System.err.println("[BTW-Locator-Client] Failed to save waypoints to "
                    + activeFile.getAbsolutePath() + ": " + e.getMessage());
        }
    }
}
