package com.btwlocator.client;

import java.util.UUID;

/**
 * Persistent client-side Waypoint data record serialized via Gson 2.2.2.
 * Coordinates (x, y, z) are stored locally for angle/distance computation only
 * and are NEVER displayed in the GUI to preserve BTW immersion rules.
 */
public class Waypoint {
    public String id;
    public String name;
    public double x;
    public double y;
    public double z;
    public int dimension;
    public String iconType;
    public int colorRGB;
    public boolean visible;

    public Waypoint() {
    }

    public Waypoint(String name, double x, double y, double z, int dimension,
                    WaypointIconType iconType, int colorRGB, boolean visible) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.iconType = iconType != null ? iconType.getSerializedName() : WaypointIconType.HOUSE.getSerializedName();
        this.colorRGB = colorRGB & 0x00FFFFFF;
        this.visible = visible;
    }

    public WaypointIconType resolveIconType() {
        return WaypointIconType.fromName(this.iconType);
    }
}
