package com.btwlocator.client;

import net.minecraft.src.MetadataSection;
import net.minecraft.src.MetadataSerializer;
import net.minecraft.src.ResourceLocation;
import net.minecraft.src.ResourcePack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;

/**
 * Built-in ResourcePack for Minecraft 1.6.4 / Legacy Fabric + BTW CE 3.1.1.
 *
 * Vanilla 1.6.4's DefaultResourcePack only exposes the "minecraft" domain (and BTW CE
 * only adds "btw"/"emi" via BTWAddon), so without registering this ResourcePack in
 * Minecraft.defaultResourcePacks, all textures under assets/btwlocator/textures/gui/*
 * render as purple/black missing textures and assets/btwlocator/lang/*.lang never load.
 *
 * Placed inside defaultResourcePacks so user resource packs can still override assets.
 */
public final class BtwLocatorResourcePack implements ResourcePack {
    public static final String DOMAIN = "btwlocator";
    private static final Set<String> DOMAINS = Collections.singleton(DOMAIN);

    private static String toClasspathPath(ResourceLocation location) {
        return "/assets/" + location.getResourceDomain() + "/" + location.getResourcePath();
    }

    @Override
    public InputStream getInputStream(ResourceLocation location) {
        if (location == null || !DOMAIN.equals(location.getResourceDomain())) {
            return null;
        }
        String path = toClasspathPath(location);
        InputStream stream = BtwLocatorResourcePack.class.getResourceAsStream(path);
        if (stream == null) {
            ClassLoader cl = BtwLocatorResourcePack.class.getClassLoader();
            if (cl != null) {
                stream = cl.getResourceAsStream(path.substring(1));
            }
        }
        return stream;
    }

    @Override
    public boolean resourceExists(ResourceLocation location) {
        if (location == null || !DOMAIN.equals(location.getResourceDomain())) {
            return false;
        }
        String path = toClasspathPath(location);
        if (BtwLocatorResourcePack.class.getResource(path) != null) {
            return true;
        }
        ClassLoader cl = BtwLocatorResourcePack.class.getClassLoader();
        return cl != null && cl.getResource(path.substring(1)) != null;
    }

    @Override
    public Set getResourceDomains() {
        return DOMAINS;
    }

    @Override
    public MetadataSection getPackMetadata(MetadataSerializer serializer, String sectionName) {
        return null;
    }

    @Override
    public BufferedImage getPackImage() {
        try (InputStream stream = BtwLocatorResourcePack.class.getResourceAsStream("/assets/btwlocator/icon.png")) {
            if (stream != null) {
                return ImageIO.read(stream);
            }
        } catch (Throwable ignored) {
            // Optional pack icon
        }
        return null;
    }

    @Override
    public String getPackName() {
        return "BTW Locator Bar";
    }
}
