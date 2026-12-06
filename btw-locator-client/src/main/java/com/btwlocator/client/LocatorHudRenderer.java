package com.btwlocator.client;

import net.minecraft.src.EntityClientPlayerMP;
import net.minecraft.src.Minecraft;
import net.minecraft.src.ResourceLocation;
import net.minecraft.src.ScaledResolution;
import net.minecraft.src.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.Collection;
import java.util.List;

/**
 * Pure OpenGL 1.1 (Tessellator / GL11) Player Locator Bar & Waypoints HUD renderer.
 *
 * - Compatible with GL4ES and mobile GPUs (Mali-G68) — zero modern shaders.
 * - Renders at exact XP bar coordinates: x = scaledWidth/2 - 91, y = scaledHeight - 29, 182x5 px.
 * - Strict Z-Order:
 *     1. Locator bar background (182x5)
 *     2. Personal Waypoints in current dimension
 *     3. Remote Player Skin Heads on top (so friends are never hidden behind home markers)
 * - Always restores GL11.glColor4f(1,1,1,1), GL_ALPHA_TEST, GL_TEXTURE_2D, and blend state
 *   so BTW status text (Hunger, Fat, Gloom, Injury) and Vanilla HUD never shift color.
 */
public final class LocatorHudRenderer {
    public static final ResourceLocation TEX_BAR_BG =
            new ResourceLocation("btwlocator", "textures/gui/locator_bar_bg.png");
    public static final ResourceLocation TEX_ARROW_UP =
            new ResourceLocation("btwlocator", "textures/gui/arrow_up.png");
    public static final ResourceLocation TEX_ARROW_DOWN =
            new ResourceLocation("btwlocator", "textures/gui/arrow_down.png");
    private static final ResourceLocation VANILLA_ICONS =
            new ResourceLocation("textures/gui/icons.png");

    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;
    private static final double USABLE_HALF_SPAN = (BAR_WIDTH * 0.5) - 4.0;
    private static final double HUD_Z = 0.0;

    private LocatorHudRenderer() {
    }

    /**
     * Determines whether the Locator Bar should replace the XP bar on this frame.
     * Shown iff xpOverrideTimer <= 0 AND (at least 1 remote player OR at least 1 visible
     * waypoint in the current dimension).
     */
    public static boolean shouldShowLocatorBar(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            return false;
        }
        if (ClientLocatorState.getXpOverrideTimer() > 0) {
            return false;
        }
        if (ClientLocatorState.hasRemoteTargets()) {
            return true;
        }
        return WaypointManager.hasVisibleWaypointsInDimension(mc.thePlayer.dimension);
    }

    /**
     * Renders the complete Locator Bar (background -> Waypoints -> Player Heads) using OpenGL 1.1.
     */
    public static void renderLocatorBar(Minecraft mc, float partialTicks) {
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        // Upload any newly downloaded skins on the main GL thread & advance 60 FPS angle smoothing
        SkinHeadManager.processPendingUploads(mc.getTextureManager());
        ClientLocatorState.stepSmoothing();

        EntityClientPlayerMP player = mc.thePlayer;
        ScaledResolution sr = new ScaledResolution(mc.gameSettings, mc.displayWidth, mc.displayHeight);
        int barX = (sr.getScaledWidth() - BAR_WIDTH) / 2;
        int barY = sr.getScaledHeight() - 29;
        double barCenterX = barX + (BAR_WIDTH * 0.5);
        double barCenterY = barY + (BAR_HEIGHT * 0.5);

        float interpYaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        double lookAzimuthRad = LocatorMath.yawToWorldAzimuthRad(interpYaw);

        double playerX = player.prevPosX + (player.posX - player.prevPosX) * partialTicks;
        double playerY = player.prevPosY + (player.posY - player.prevPosY) * partialTicks;
        double playerZ = player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks;

        // Save/configure deterministic OpenGL 1.1 state (GL4ES / Mali-G68 safe)
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        try {
            // 1. Background bar (182x5)
            mc.getTextureManager().bindTexture(TEX_BAR_BG);
            drawTexturedQuad(barX, barY, BAR_WIDTH, BAR_HEIGHT, 1.0F, 1.0F, 1.0F, 1.0F);

            // 2. Personal Waypoints FIRST (lower Z-order so friends render cleanly on top)
            List<Waypoint> visibleWaypoints = WaypointManager.getVisibleWaypointsForDimension(player.dimension);
            for (Waypoint wp : visibleWaypoints) {
                double dx = wp.x - playerX;
                double dy = wp.y - playerY;
                double dz = wp.z - playerZ;

                double normOffset = LocatorMath.computeWaypointNormalizedOffset(dx, dz, lookAzimuthRad);
                if (Double.isNaN(normOffset)) {
                    continue;
                }

                byte tier = LocatorMath.computeDistanceTier(dx, dy, dz);
                byte verticalState = LocatorMath.computeVerticalState(dx, dy, dz);

                int iconSize = LocatorMath.tierToIconSize(tier);
                float alpha = LocatorMath.tierToAlpha(tier);
                double drawX = barCenterX + normOffset * USABLE_HALF_SPAN - (iconSize * 0.5);
                double drawY = barCenterY - (iconSize * 0.5);

                // 1px dark border frame behind waypoint icon
                drawSolidQuad(drawX - 1.0, drawY - 1.0, iconSize + 2.0, iconSize + 2.0,
                        0.04F, 0.05F, 0.07F, alpha * 0.85F);

                // Tinted white waypoint icon
                float r = ((wp.colorRGB >> 16) & 0xFF) / 255.0F;
                float g = ((wp.colorRGB >> 8) & 0xFF) / 255.0F;
                float b = (wp.colorRGB & 0xFF) / 255.0F;
                mc.getTextureManager().bindTexture(wp.resolveIconType().getTexture());
                drawTexturedQuad(drawX, drawY, iconSize, iconSize, r, g, b, alpha);

                drawVerticalArrow(mc, verticalState, drawX + (iconSize * 0.5), drawY, iconSize, alpha);
            }

            // 3. Remote Player Skin Heads LAST (highest Z-order on top of Waypoints)
            Collection<ClientLocatorState.RemoteTarget> targets = ClientLocatorState.getRemoteTargetsSnapshot();
            for (ClientLocatorState.RemoteTarget target : targets) {
                double normOffset = LocatorMath.computeNormalizedBarOffset(target.smoothedAzimuth, lookAzimuthRad);
                if (Double.isNaN(normOffset)) {
                    continue;
                }

                int iconSize = LocatorMath.tierToIconSize(target.distanceTier);
                float alpha = LocatorMath.tierToAlpha(target.distanceTier);
                double drawX = barCenterX + normOffset * USABLE_HALF_SPAN - (iconSize * 0.5);
                double drawY = barCenterY - (iconSize * 0.5);

                String username = ClientLocatorState.getPlayerName(target.playerId);
                ResourceLocation loadedSkin = SkinHeadManager.getLoadedSkinOrRequest(username);

                if (loadedSkin != null) {
                    // Loaded skin head with crisp 1px black border
                    drawSolidQuad(drawX - 1.0, drawY - 1.0, iconSize + 2.0, iconSize + 2.0,
                            0.0F, 0.0F, 0.0F, alpha);
                    mc.getTextureManager().bindTexture(loadedSkin);
                    drawTexturedQuad(drawX, drawY, iconSize, iconSize, 1.0F, 1.0F, 1.0F, alpha);
                } else {
                    // Offline / loading fallback: Steve head with 1px deterministic bright player border
                    int borderRgb = SkinHeadManager.getDeterministicBorderColorRGB(
                            username != null ? username : String.valueOf(target.playerId)
                    );
                    float br = ((borderRgb >> 16) & 0xFF) / 255.0F;
                    float bg = ((borderRgb >> 8) & 0xFF) / 255.0F;
                    float bb = (borderRgb & 0xFF) / 255.0F;
                    drawSolidQuad(drawX - 1.0, drawY - 1.0, iconSize + 2.0, iconSize + 2.0,
                            br, bg, bb, alpha);
                    mc.getTextureManager().bindTexture(SkinHeadManager.STEVE_HEAD_TEXTURE);
                    drawTexturedQuad(drawX, drawY, iconSize, iconSize, 1.0F, 1.0F, 1.0F, alpha);
                }

                drawVerticalArrow(mc, target.verticalState, drawX + (iconSize * 0.5), drawY, iconSize, alpha);
            }
        } finally {
            // Mandatory GL state restoration for BTW HUD status text and Vanilla overlay
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            mc.getTextureManager().bindTexture(VANILLA_ICONS);
        }
    }

    private static void drawVerticalArrow(Minecraft mc, byte verticalState,
                                          double centerX, double iconTopY, int iconSize, float alpha) {
        if (verticalState == ClientProtocol.VERTICAL_LEVEL) {
            return;
        }
        double arrowW = 5.0;
        double arrowH = 3.0;
        double arrowX = centerX - (arrowW * 0.5);
        if (verticalState == ClientProtocol.VERTICAL_ABOVE) {
            double arrowY = iconTopY - 1.0 - arrowH - 1.0;
            mc.getTextureManager().bindTexture(TEX_ARROW_UP);
            drawTexturedQuad(arrowX, arrowY, arrowW, arrowH, 1.0F, 1.0F, 1.0F, alpha);
        } else if (verticalState == ClientProtocol.VERTICAL_BELOW) {
            double arrowY = iconTopY + iconSize + 1.0 + 1.0;
            mc.getTextureManager().bindTexture(TEX_ARROW_DOWN);
            drawTexturedQuad(arrowX, arrowY, arrowW, arrowH, 1.0F, 1.0F, 1.0F, alpha);
        }
    }

    private static void drawTexturedQuad(double x, double y, double w, double h,
                                         float r, float g, float b, float a) {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(r, g, b, a);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, HUD_Z, 0.0, 1.0);
        tess.addVertexWithUV(x + w, y + h, HUD_Z, 1.0, 1.0);
        tess.addVertexWithUV(x + w, y, HUD_Z, 1.0, 0.0);
        tess.addVertexWithUV(x, y, HUD_Z, 0.0, 0.0);
        tess.draw();
    }

    private static void drawSolidQuad(double x, double y, double w, double h,
                                      float r, float g, float b, float a) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(r, g, b, a);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertex(x, y + h, HUD_Z);
        tess.addVertex(x + w, y + h, HUD_Z);
        tess.addVertex(x + w, y, HUD_Z);
        tess.addVertex(x, y, HUD_Z);
        tess.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }
}
