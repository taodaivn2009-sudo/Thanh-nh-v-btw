package com.btwlocator.client.mixin;

import net.minecraft.src.Minecraft;
import net.minecraft.src.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes Minecraft's private currentServerData field so WaypointManager can resolve
 * per-server storage filenames cleanly on Multiplayer servers.
 */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("currentServerData")
    ServerData btwLocator$getCurrentServerData();
}
