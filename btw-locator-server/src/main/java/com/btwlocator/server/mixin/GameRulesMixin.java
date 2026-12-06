package com.btwlocator.server.mixin;

import com.btwlocator.server.ServerProtocol;
import net.minecraft.src.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers /gamerule locatorBar (default "true") in Vanilla + BTW CE 3.1.1 GameRules.
 * Note: BTW's GameRules(WorldInfo) constructor delegates to GameRules(), so injecting at
 * <init>()V covers both constructors cleanly.
 */
@Mixin(GameRules.class)
public abstract class GameRulesMixin {
    @Shadow
    public abstract void addGameRule(String par1Str, String par2Str);

    @Inject(method = "<init>()V", at = @At("RETURN"))
    private void btwLocator$registerGameRule(CallbackInfo ci) {
        this.addGameRule(ServerProtocol.GAMERULE_LOCATOR_BAR, "true");
    }
}
