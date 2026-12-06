package com.btwlocator.client.mixin;

import com.btwlocator.client.LocatorHudRenderer;
import net.minecraft.src.GuiIngame;
import net.minecraft.src.Minecraft;
import net.minecraft.src.PlayerControllerMP;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Surgically hooks ONLY the XP bar condition (PlayerControllerMP.func_78763_f) inside
 * GuiIngame.renderGameOverlay(FZII)V.
 *
 * Never overrides renderGameOverlay so all Better Than Wolves status texts (Hunger, Fat,
 * Gloom, Injury) drawn above the XP bar remain completely intact and unobstructed.
 */
@Mixin(GuiIngame.class)
public abstract class GuiIngameMixin {
    @Shadow
    @Final
    private Minecraft mc;

    @Unique
    private float btwLocator$partialTicks = 1.0F;

    @Inject(method = "renderGameOverlay(FZII)V", at = @At("HEAD"))
    private void btwLocator$capturePartialTicks(float partialTicks, boolean hasScreen,
                                                int mouseX, int mouseY, CallbackInfo ci) {
        this.btwLocator$partialTicks = partialTicks;
    }

    @Redirect(
            method = "renderGameOverlay(FZII)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/src/PlayerControllerMP;func_78763_f()Z"
            )
    )
    private boolean btwLocator$redirectXpBar(PlayerControllerMP playerController) {
        if (LocatorHudRenderer.shouldShowLocatorBar(this.mc)) {
            LocatorHudRenderer.renderLocatorBar(this.mc, this.btwLocator$partialTicks);
            // Suppress Vanilla XP bar and XP level text while Locator Bar is displayed
            return false;
        }
        return playerController.func_78763_f();
    }
}
