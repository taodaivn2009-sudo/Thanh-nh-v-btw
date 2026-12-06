package com.btwlocator.client;

import net.minecraft.src.ResourceLocation;
import net.minecraft.src.StatCollector;

/**
 * The 4 Waypoint icons (House, Pickaxe, Star, Flag) backed by transparent white PNGs
 * tinted dynamically via GL11.glColor4f.
 */
public enum WaypointIconType {
    HOUSE("HOUSE", "gui.btwlocator.icon.house",
            new ResourceLocation("btwlocator", "textures/gui/waypoint_house.png")),
    PICKAXE("PICKAXE", "gui.btwlocator.icon.pickaxe",
            new ResourceLocation("btwlocator", "textures/gui/waypoint_pickaxe.png")),
    STAR("STAR", "gui.btwlocator.icon.star",
            new ResourceLocation("btwlocator", "textures/gui/waypoint_star.png")),
    FLAG("FLAG", "gui.btwlocator.icon.flag",
            new ResourceLocation("btwlocator", "textures/gui/waypoint_flag.png"));

    private final String serializedName;
    private final String langKey;
    private final ResourceLocation texture;

    WaypointIconType(String serializedName, String langKey, ResourceLocation texture) {
        this.serializedName = serializedName;
        this.langKey = langKey;
        this.texture = texture;
    }

    public String getSerializedName() {
        return serializedName;
    }

    public ResourceLocation getTexture() {
        return texture;
    }

    public String getDisplayName() {
        return StatCollector.translateToLocal(langKey);
    }

    public WaypointIconType next() {
        WaypointIconType[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }

    public static WaypointIconType fromName(String name) {
        if (name == null) {
            return HOUSE;
        }
        for (WaypointIconType type : values()) {
            if (type.serializedName.equalsIgnoreCase(name)) {
                return type;
            }
        }
        return HOUSE;
    }
}
