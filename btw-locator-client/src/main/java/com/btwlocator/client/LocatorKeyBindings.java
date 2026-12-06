package com.btwlocator.client;

import net.minecraft.src.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * Registers the configurable client keybinding (default: 'B') to open GuiWaypointManager.
 */
public final class LocatorKeyBindings {
    public static final KeyBinding OPEN_WAYPOINTS =
            new KeyBinding("key.btwlocator.waypoints", Keyboard.KEY_B);

    private LocatorKeyBindings() {
    }
}
