package com.btwlocator.server;

import net.minecraft.src.Packet250CustomPayload;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Self-contained network protocol definitions and binary codecs for btw-locator-server.
 * Duplicated independently in each module so Server and Client JARs have zero cross-module
 * runtime dependencies.
 *
 * All channel names strictly satisfy Minecraft 1.6.4 Packet250CustomPayload limit (<= 20 chars).
 */
public final class ServerProtocol {
    public static final String CHANNEL_HELLO = "BTWLoc|Hello"; // 12 chars
    public static final String CHANNEL_NAMES = "BTWLoc|Names"; // 12 chars
    public static final String CHANNEL_SYNC  = "BTWLoc|Sync";  // 11 chars

    public static final int PROTOCOL_VERSION = 1;
    public static final String GAMERULE_LOCATOR_BAR = "locatorBar";
    public static final int SYNC_INTERVAL_TICKS = 5;

    // Distance tier thresholds (blocks)
    public static final double TIER_0_MAX = 179.0;
    public static final double TIER_1_MAX = 230.0;
    public static final double TIER_2_MAX = 281.0;

    // Vertical angle threshold (~30 degrees)
    public static final double VERTICAL_THRESHOLD_RAD = Math.toRadians(30.0);

    // Vertical state constants
    public static final byte VERTICAL_LEVEL = 0;
    public static final byte VERTICAL_ABOVE = 1;
    public static final byte VERTICAL_BELOW = -1;

    private ServerProtocol() {
    }

    /**
     * Compact privacy-safe target entry transmitted over BTWLoc|Sync.
     * Contains NO raw world coordinates (X, Y, Z).
     */
    public static final class SyncEntry {
        public final short playerId;
        public final float azimuth;
        public final byte distanceTier;
        public final byte verticalState;

        public SyncEntry(short playerId, float azimuth, byte distanceTier, byte verticalState) {
            this.playerId = playerId;
            this.azimuth = azimuth;
            this.distanceTier = distanceTier;
            this.verticalState = verticalState;
        }
    }

    /**
     * Computes world azimuth in radians from observer to target: atan2(dz, dx).
     */
    public static float computeAzimuth(double dx, double dz) {
        return (float) Math.atan2(dz, dx);
    }

    /**
     * Computes discrete distance tier:
     * 0: < 179 blocks
     * 1: 179 - 229 blocks
     * 2: 230 - 280 blocks
     * 3: >= 281 blocks
     */
    public static byte computeDistanceTier(double dx, double dy, double dz) {
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < TIER_0_MAX) {
            return 0;
        }
        if (dist < TIER_1_MAX) {
            return 1;
        }
        if (dist < TIER_2_MAX) {
            return 2;
        }
        return 3;
    }

    /**
     * Computes vertical elevation indicator based on elevation angle atan2(dy, horizDist)
     * exceeding +/- 30 degrees.
     */
    public static byte computeVerticalState(double dx, double dy, double dz) {
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < 0.001) {
            if (dy > 2.0) {
                return VERTICAL_ABOVE;
            }
            if (dy < -2.0) {
                return VERTICAL_BELOW;
            }
            return VERTICAL_LEVEL;
        }
        double pitchRad = Math.atan2(dy, horizDist);
        if (pitchRad > VERTICAL_THRESHOLD_RAD) {
            return VERTICAL_ABOVE;
        }
        if (pitchRad < -VERTICAL_THRESHOLD_RAD) {
            return VERTICAL_BELOW;
        }
        return VERTICAL_LEVEL;
    }

    /**
     * Parses protocol version from a client's BTWLoc|Hello payload.
     * Returns -1 if malformed.
     */
    public static int readHelloVersion(byte[] data) {
        if (data == null || data.length < 4) {
            return -1;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            return in.readInt();
        } catch (IOException e) {
            return -1;
        }
    }

    /**
     * Encodes full snapshot of active playerId <-> username mappings for BTWLoc|Names.
     */
    public static Packet250CustomPayload createNamesPacket(Map<Short, String> idToUsername) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(64);
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeShort(idToUsername.size());
            for (Map.Entry<Short, String> entry : idToUsername.entrySet()) {
                out.writeShort(entry.getKey());
                out.writeUTF(entry.getValue());
            }
        } catch (IOException ignored) {
            // ByteArrayOutputStream never throws IOException
        }
        return new Packet250CustomPayload(CHANNEL_NAMES, baos.toByteArray());
    }

    /**
     * Encodes list of privacy-safe SyncEntry records for BTWLoc|Sync.
     * Each entry is exactly 8 bytes: short(2) + float(4) + byte(1) + byte(1).
     */
    public static Packet250CustomPayload createSyncPacket(List<SyncEntry> entries) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(2 + entries.size() * 8);
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeShort(entries.size());
            for (SyncEntry entry : entries) {
                out.writeShort(entry.playerId);
                out.writeFloat(entry.azimuth);
                out.writeByte(entry.distanceTier);
                out.writeByte(entry.verticalState);
            }
        } catch (IOException ignored) {
            // ByteArrayOutputStream never throws IOException
        }
        return new Packet250CustomPayload(CHANNEL_SYNC, baos.toByteArray());
    }

    /**
     * Encodes an empty BTWLoc|Sync packet (used when /gamerule locatorBar is false
     * or when no targets are visible in the observer's dimension).
     */
    public static Packet250CustomPayload createEmptySyncPacket() {
        byte[] payload = new byte[]{0, 0};
        return new Packet250CustomPayload(CHANNEL_SYNC, payload);
    }
}
