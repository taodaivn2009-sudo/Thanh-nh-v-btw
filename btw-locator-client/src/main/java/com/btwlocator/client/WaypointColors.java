package com.btwlocator.client;

import net.minecraft.src.StatCollector;

/**
 * 8 vivid, high-contrast preset colors for personal Waypoints.
 */
public final class WaypointColors {
    public static final class Preset {
        public final String langKey;
        public final int rgb;

        public Preset(String langKey, int rgb) {
            this.langKey = langKey;
            this.rgb = rgb;
        }

        public String getDisplayName() {
            return StatCollector.translateToLocal(langKey);
        }
    }

    public static final Preset[] PRESETS = new Preset[]{
            new Preset("gui.btwlocator.color.red",     0xEF4444),
            new Preset("gui.btwlocator.color.amber",   0xF59E0B),
            new Preset("gui.btwlocator.color.emerald", 0x22C55E),
            new Preset("gui.btwlocator.color.cyan",    0x06B6D4),
            new Preset("gui.btwlocator.color.blue",    0x3B82F6),
            new Preset("gui.btwlocator.color.violet",  0xA855F7),
            new Preset("gui.btwlocator.color.pink",    0xEC4899),
            new Preset("gui.btwlocator.color.white",   0xF8FAFC)
    };

    private WaypointColors() {
    }

    public static Preset getByIndex(int index) {
        int safe = ((index % PRESETS.length) + PRESETS.length) % PRESETS.length;
        return PRESETS[safe];
    }
}
