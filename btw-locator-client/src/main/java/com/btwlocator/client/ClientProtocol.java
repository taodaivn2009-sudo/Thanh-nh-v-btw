package com.btwlocator.client;

import net.minecraft.src.Packet250CustomPayload;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Self-contained network protocol definitions and binary codecs for btw-locator-client.
 * Zero dependency on btw-locator-server classes to prevent NoClassDefFoundError when
 * installed standalone.
 */
public final class ClientProtocol {
    public static final String CHANNEL_HELLO = "BTWLoc|Hello"; // 12 chars
    public static final String CHANNEL_NAMES = "BTWLoc|Names"; // 12 chars
    public static final String CHANNEL_SYNC  = "BTWLoc|Sync";  // 11 chars

    public static final int PROTOCOL_VERSION = 1;

    public static final byte VERTICAL_LEVEL = 0;
    public static final byte VERTICAL_ABOVE = 1;
    public static final byte VERTICAL_BELOW = -1;

    private ClientProtocol() {
    }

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
     * Builds the opt-in BTWLoc|Hello handshake packet sent upon NetClientHandler.handleLogin.
     */
    public static Packet250CustomPayload createHelloPacket() {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(4);
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(PROTOCOL_VERSION);
        } catch (IOException ignored) {
            // ByteArrayOutputStream never throws IOException
        }
        return new Packet250CustomPayload(CHANNEL_HELLO, baos.toByteArray());
    }

    /**
     * Decodes a BTWLoc|Names snapshot mapping short playerId -> String username.
     */
    public static Map<Short, String> readNamesPacket(byte[] data) {
        Map<Short, String> map = new LinkedHashMap<Short, String>();
        if (data == null || data.length < 2) {
            return map;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int count = in.readUnsignedShort();
            for (int i = 0; i < count; i++) {
                short id = in.readShort();
                String username = in.readUTF();
                map.put(id, username);
            }
        } catch (IOException ignored) {
            // Ignore malformed packets safely
        }
        return map;
    }

    /**
     * Decodes a BTWLoc|Sync payload containing privacy-safe target direction entries.
     */
    public static List<SyncEntry> readSyncPacket(byte[] data) {
        List<SyncEntry> list = new ArrayList<SyncEntry>();
        if (data == null || data.length < 2) {
            return list;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int count = in.readUnsignedShort();
            for (int i = 0; i < count; i++) {
                short playerId = in.readShort();
                float azimuth = in.readFloat();
                byte distanceTier = in.readByte();
                byte verticalState = in.readByte();
                list.add(new SyncEntry(playerId, azimuth, distanceTier, verticalState));
            }
        } catch (IOException ignored) {
            // Ignore malformed packets safely
        }
        return list;
    }
}
