package com.btwlocator.client.mixin;

import com.btwlocator.client.BtwLocatorResourcePack;
import com.btwlocator.client.ClientLocatorState;
import com.btwlocator.client.GuiWaypointManager;
import com.btwlocator.client.LocatorKeyBindings;
import com.btwlocator.client.WaypointManager;
import net.minecraft.src.Minecraft;
import net.minecraft.src.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Hooks Minecraft startup resource pack registration, client tick loop, and world load/unload:
 * - Registers BtwLocatorResourcePack in defaultResourcePacks so assets/btwlocator textures & lang files load.
 * - Opens GuiWaypointManager when the configured Waypoints key ('B') is pressed in-game.
 * - Tracks XP changes every tick to drive the 100-tick (5s) xpOverrideTimer.
 * - Automatically loads per-world/per-server Waypoints JSON on join and clears memory cache on quit.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    private List defaultResourcePacks;

    @SuppressWarnings("unchecked")
    @Inject(method = "addDefaultResourcePack", at = @At("TAIL"))
    private void btwLocator$addDefaultResourcePack(CallbackInfo ci) {
        if (this.defaultResourcePacks == null) {
            return;
        }
        for (Object pack : this.defaultResourcePacks) {
            if (pack instanceof BtwLocatorResourcePack) {
                return;
            }
        }
        this.defaultResourcePacks.add(new BtwLocatorResourcePack());
    }

    @Inject(method = "runTick", at = @At("TAIL"))
    private void btwLocator$onClientTick(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.theWorld != null && mc.thePlayer != null) {
            ClientLocatorState.onClientTick(mc.thePlayer);
            if (mc.currentScreen == null && LocatorKeyBindings.OPEN_WAYPOINTS.isPressed()) {
                mc.displayGuiScreen(new GuiWaypointManager());
            }
        }
    }

    @Inject(method = "loadWorld(Lnet/minecraft/src/WorldClient;Ljava/lang/String;)V", at = @At("TAIL"))
    private void btwLocator$onLoadWorld(WorldClient worldClient, String message, CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (worldClient == null) {
            ClientLocatorState.clearAll();
            WaypointManager.clearMemoryCache();
        } else {
            WaypointManager.onWorldChanged(mc);
        }
    }
}
