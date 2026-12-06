package com.btwlocator.client;

import net.minecraft.src.EntityPlayer;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Holds live client-side locator state:
 * - Server-synced playerId <-> username table
 * - Server-synced remote targets with 60 FPS shortest-angle smoothing
 * - XP change detector & 100-tick (5 second) XP override timer
 */
public final class ClientLocatorState {
    public static final int XP_OVERRIDE_DURATION_TICKS = 100; // 5 seconds at 20 TPS
    private static final double SMOOTH_RATE_PER_SECOND = 14.0;

    public static final class RemoteTarget {
        public final short playerId;
        public double targetAzimuth;
        public double smoothedAzimuth;
        public byte distanceTier;
        public byte verticalState;

        public RemoteTarget(short playerId, float azimuth, byte distanceTier, byte verticalState) {
            this.playerId = playerId;
            this.targetAzimuth = azimuth;
            this.smoothedAzimuth = azimuth;
            this.distanceTier = distanceTier;
            this.verticalState = verticalState;
        }
    }

    private static final Map<Short, String> playerNames = new LinkedHashMap<Short, String>();
    private static final Map<Short, RemoteTarget> remoteTargets = new LinkedHashMap<Short, RemoteTarget>();

    private static int xpOverrideTimer = 0;
    private static boolean xpTrackingInitialized = false;
    private static float lastExperience = 0.0F;
    private static int lastExperienceLevel = 0;
    private static long lastRenderNanos = 0L;

    private ClientLocatorState() {
    }

    /**
     * Replaces the playerId <-> username map upon receiving BTWLoc|Names.
     */
    public static synchronized void updateNames(Map<Short, String> newNames) {
        playerNames.clear();
        if (newNames != null) {
            playerNames.putAll(newNames);
        }
    }

    /**
     * Applies a BTWLoc|Sync snapshot. Existing targets keep their smoothedAzimuth so they
     * glide smoothly toward the updated targetAzimuth between 5-tick server packets.
     */
    public static synchronized void updateTargets(List<ClientProtocol.SyncEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            remoteTargets.clear();
            return;
        }
        Set<Short> activeIds = new HashSet<Short>(entries.size());
        for (ClientProtocol.SyncEntry entry : entries) {
            activeIds.add(entry.playerId);
            RemoteTarget existing = remoteTargets.get(entry.playerId);
            if (existing == null) {
                remoteTargets.put(entry.playerId,
                        new RemoteTarget(entry.playerId, entry.azimuth, entry.distanceTier, entry.verticalState));
            } else {
                existing.targetAzimuth = entry.azimuth;
                existing.distanceTier = entry.distanceTier;
                existing.verticalState = entry.verticalState;
            }
        }
        remoteTargets.keySet().retainAll(activeIds);
    }

    /**
     * Advances smooth shortest-angle interpolation on every render frame (60+ FPS).
     */
    public static synchronized void stepSmoothing() {
        long now = System.nanoTime();
        if (lastRenderNanos == 0L) {
            lastRenderNanos = now;
            return;
        }
        double dt = (now - lastRenderNanos) / 1_000_000_000.0;
        lastRenderNanos = now;
        if (dt <= 0.0) {
            return;
        }
        if (dt > 0.25) {
            dt = 0.25;
        }
        double alpha = 1.0 - Math.exp(-SMOOTH_RATE_PER_SECOND * dt);
        for (RemoteTarget target : remoteTargets.values()) {
            target.smoothedAzimuth = LocatorMath.lerpAngleRad(target.smoothedAzimuth, target.targetAzimuth, alpha);
        }
    }

    /**
     * Called once per client tick to track XP bar / level changes and decrement xpOverrideTimer.
     */
    public static void onClientTick(EntityPlayer player) {
        if (player == null) {
            xpTrackingInitialized = false;
            xpOverrideTimer = 0;
            return;
        }

        if (!xpTrackingInitialized) {
            xpTrackingInitialized = true;
            lastExperience = player.experience;
            lastExperienceLevel = player.experienceLevel;
            return;
        }

        boolean xpChanged = Math.abs(player.experience - lastExperience) > 1.0E-5F
                || player.experienceLevel != lastExperienceLevel;
        if (xpChanged) {
            lastExperience = player.experience;
            lastExperienceLevel = player.experienceLevel;
            xpOverrideTimer = XP_OVERRIDE_DURATION_TICKS;
        } else if (xpOverrideTimer > 0) {
            xpOverrideTimer--;
        }
    }

    public static int getXpOverrideTimer() {
        return xpOverrideTimer;
    }

    public static synchronized String getPlayerName(short playerId) {
        return playerNames.get(playerId);
    }

    public static synchronized boolean hasRemoteTargets() {
        return !remoteTargets.isEmpty();
    }

    public static synchronized Collection<RemoteTarget> getRemoteTargetsSnapshot() {
        if (remoteTargets.isEmpty()) {
            return Collections.emptyList();
        }
        return new java.util.ArrayList<RemoteTarget>(remoteTargets.values());
    }

    /**
     * Clears server-synchronized data when disconnecting from a server or switching worlds.
     */
    public static synchronized void clearServerData() {
        playerNames.clear();
        remoteTargets.clear();
        lastRenderNanos = 0L;
    }

    /**
     * Clears all transient locator state when returning to the main menu.
     */
    public static synchronized void clearAll() {
        clearServerData();
        xpOverrideTimer = 0;
        xpTrackingInitialized = false;
        lastExperience = 0.0F;
        lastExperienceLevel = 0;
    }
}
