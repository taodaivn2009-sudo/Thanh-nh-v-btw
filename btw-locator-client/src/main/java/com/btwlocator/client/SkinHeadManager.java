package com.btwlocator.client;

import net.minecraft.src.DynamicTexture;
import net.minecraft.src.ResourceLocation;
import net.minecraft.src.TextureManager;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Asynchronous player skin head downloader and DynamicTexture cache.
 *
 * - Downloads 16x16 helm-merged heads on background daemon threads (4s connect/read timeout):
 *   Primary:  https://minotar.net/helm/{username}/16.png
 *   Fallback: https://mc-heads.net/avatar/{username}/16
 * - Uploads BufferedImages into DynamicTexture on the main OpenGL render thread and caches
 *   Map<String, ResourceLocation> for the entire play session.
 * - Offline / loading / failed skins fall back to bundled Steve head + deterministic bright
 *   1px border color hashed from the username.
 */
public final class SkinHeadManager {
    public static final ResourceLocation STEVE_HEAD_TEXTURE =
            new ResourceLocation("btwlocator", "textures/gui/steve_head.png");

    private static final int HTTP_TIMEOUT_MS = 4000;
    private static final String USER_AGENT = "BTWLocatorBar-MC1.6.4/1.0";

    private static final class PendingUpload {
        final String key;
        final BufferedImage image;

        PendingUpload(String key, BufferedImage image) {
            this.key = key;
            this.image = image;
        }
    }

    private static final Map<String, ResourceLocation> textureCache =
            Collections.synchronizedMap(new HashMap<String, ResourceLocation>());
    private static final Set<String> requestedUsers =
            Collections.synchronizedSet(new HashSet<String>());
    private static final ConcurrentLinkedQueue<PendingUpload> pendingUploads =
            new ConcurrentLinkedQueue<PendingUpload>();

    private static final ExecutorService downloadExecutor = Executors.newFixedThreadPool(2, new ThreadFactory() {
        private int count = 1;

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "BTWLocator-SkinFetcher-" + (count++));
            t.setDaemon(true);
            return t;
        }
    });

    private SkinHeadManager() {
    }

    /**
     * Uploads any completed skin downloads into OpenGL DynamicTextures on the main render thread.
     */
    public static void processPendingUploads(TextureManager textureManager) {
        if (textureManager == null) {
            return;
        }
        int processed = 0;
        PendingUpload item;
        while (processed < 4 && (item = pendingUploads.poll()) != null) {
            processed++;
            try {
                DynamicTexture dynTex = new DynamicTexture(item.image);
                ResourceLocation loc = textureManager.getDynamicTextureLocation("btwloc_head_" + item.key, dynTex);
                textureCache.put(item.key, loc);
            } catch (Throwable ignored) {
                // Keep fallback Steve head if GL upload fails
            }
        }
    }

    /**
     * Returns the cached ResourceLocation for a player's skin head if already loaded,
     * or triggers an asynchronous background download and returns null (caller renders Steve fallback).
     */
    public static ResourceLocation getLoadedSkinOrRequest(String username) {
        if (username == null || username.isEmpty()) {
            return null;
        }
        String key = username.toLowerCase(Locale.ROOT);
        ResourceLocation cached = textureCache.get(key);
        if (cached != null) {
            return cached;
        }
        if (requestedUsers.add(key)) {
            final String rawName = username;
            final String cacheKey = key;
            downloadExecutor.submit(new Runnable() {
                @Override
                public void run() {
                    BufferedImage img = fetchSkinHeadWithFallback(rawName);
                    if (img != null) {
                        pendingUploads.offer(new PendingUpload(cacheKey, img));
                    }
                }
            });
        }
        return null;
    }

    /**
     * Computes a deterministic bright, easily distinguishable RGB border color from a username
     * for offline / loading Steve-head fallback rendering.
     */
    public static int getDeterministicBorderColorRGB(String username) {
        if (username == null || username.isEmpty()) {
            return 0xFFE6A532;
        }
        int hash = 216613626;
        for (int i = 0; i < username.length(); i++) {
            hash ^= username.charAt(i);
            hash *= 16777619;
        }
        float hue = ((hash & 0x7FFFFFFF) % 360) / 360.0F;
        float saturation = 0.78F;
        float brightness = 0.96F;
        return Color.HSBtoRGB(hue, saturation, brightness) & 0x00FFFFFF;
    }

    private static BufferedImage fetchSkinHeadWithFallback(String username) {
        String encoded;
        try {
            encoded = URLEncoder.encode(username, "UTF-8");
        } catch (Exception e) {
            encoded = username;
        }

        // Primary: Minotar helm (includes hat/hair overlay layer)
        BufferedImage img = downloadPng("https://minotar.net/helm/" + encoded + "/16.png");
        if (img != null) {
            return img;
        }

        // Fallback: MC-Heads avatar (also includes helm overlay)
        return downloadPng("https://mc-heads.net/avatar/" + encoded + "/16");
    }

    private static BufferedImage downloadPng(String urlString) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(HTTP_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestMethod("GET");

            int status = conn.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                return null;
            }
            try (InputStream in = conn.getInputStream()) {
                BufferedImage img = ImageIO.read(in);
                if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
                    return img;
                }
            }
        } catch (IOException ignored) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return null;
    }
}
