package com.btwlocator.client.mixin;

import com.btwlocator.client.LocatorKeyBindings;
import net.minecraft.src.GameSettings;
import net.minecraft.src.KeyBinding;
import net.minecraft.src.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.Arrays;

/**
 * Appends the configurable Waypoint Manager keybinding (default 'B') into GameSettings.keyBindings
 * immediately prior to loadOptions() so user key rebinds persist automatically in options.txt.
 */
@Mixin(GameSettings.class)
public abstract class GameSettingsMixin {
    @Shadow
    public KeyBinding[] keyBindings;

    @Inject(method = "<init>(Lnet/minecraft/src/Minecraft;Ljava/io/File;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/src/GameSettings;loadOptions()V"))
    private void btwLocator$registerKeyBinding(Minecraft mc, File optionsFile, CallbackInfo ci) {
        if (this.keyBindings == null) {
            this.keyBindings = new KeyBinding[]{LocatorKeyBindings.OPEN_WAYPOINTS};
            return;
        }
        for (KeyBinding kb : this.keyBindings) {
            if (kb == LocatorKeyBindings.OPEN_WAYPOINTS) {
                return;
            }
        }
        KeyBinding[] expanded = Arrays.copyOf(this.keyBindings, this.keyBindings.length + 1);
        expanded[this.keyBindings.length] = LocatorKeyBindings.OPEN_WAYPOINTS;
        this.keyBindings = expanded;
    }
}
