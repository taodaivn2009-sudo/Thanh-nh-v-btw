package com.btwlocator.client;

/**
 * Pure angle, FOV projection, distance tier, and vertical indicator math for the Locator Bar.
 *
 * Minecraft 1.6.4 yaw convention:
 * - yaw = 0 deg   -> +Z (South), world azimuth = +PI/2
 * - yaw = 90 deg  -> -X (West),  world azimuth = +PI
 * - yaw = 180 deg -> -Z (North), world azimuth = -PI/2
 * - yaw = 270 deg -> +X (East),  world azimuth = 0
 * Therefore lookAzimuthRad = toRadians(rotationYaw) + PI/2.
 * Positive delta (targetAzimuth - lookAzimuth) lies to the player's RIGHT on screen.
 */
public final class LocatorMath {
    public static final double FOV_HALF_RAD = Math.toRadians(60.0); // 120-degree horizontal window
    public static final double VERTICAL_THRESHOLD_RAD = Math.toRadians(30.0);
    public static final double WAYPOINT_CENTER_RADIUS = 3.0;

    public static final double TIER_0_MAX = 179.0;
    public static final double TIER_1_MAX = 230.0;
    public static final double TIER_2_MAX = 281.0;

    private LocatorMath() {
    }

    /**
     * Converts interpolated Minecraft player rotationYaw (degrees) into world azimuth (radians)
     * matching Math.atan2(dz, dx).
     */
    public static double yawToWorldAzimuthRad(float interpolatedYawDeg) {
        return wrapRadians(Math.toRadians(interpolatedYawDeg) + Math.PI * 0.5);
    }

    /**
     * Wraps an angle in radians to the range [-PI, +PI].
     */
    public static double wrapRadians(double rad) {
        double wrapped = rad % (Math.PI * 2.0);
        if (wrapped > Math.PI) {
            wrapped -= Math.PI * 2.0;
        } else if (wrapped < -Math.PI) {
            wrapped += Math.PI * 2.0;
        }
        return wrapped;
    }

    /**
     * Interpolates along the shortest angular arc between two angles in radians.
     */
    public static double lerpAngleRad(double currentRad, double targetRad, double alpha) {
        double clampedAlpha = Math.max(0.0, Math.min(1.0, alpha));
        double diff = wrapRadians(targetRad - currentRad);
        return wrapRadians(currentRad + diff * clampedAlpha);
    }

    /**
     * Computes relative horizontal offset in [-1.0, +1.0] across the 120-degree FOV window.
     * Returns Double.NaN when the target is outside [-60 deg, +60 deg] and should be hidden.
     */
    public static double computeNormalizedBarOffset(double targetAzimuthRad, double lookAzimuthRad) {
        double delta = wrapRadians(targetAzimuthRad - lookAzimuthRad);
        if (Math.abs(delta) > FOV_HALF_RAD) {
            return Double.NaN;
        }
        return delta / FOV_HALF_RAD;
    }

    /**
     * Computes normalized bar offset for a client-side Waypoint.
     * If horizontal distance < 3 blocks, pins to center (0.0) and avoids division by zero.
     */
    public static double computeWaypointNormalizedOffset(double dx, double dz, double lookAzimuthRad) {
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < WAYPOINT_CENTER_RADIUS) {
            return 0.0;
        }
        double targetAzimuth = Math.atan2(dz, dx);
        return computeNormalizedBarOffset(targetAzimuth, lookAzimuthRad);
    }

    /**
     * Computes 4-tier distance bracket for waypoints (matching server player brackets):
     * 0: < 179 blocks, 1: 179-229, 2: 230-280, 3: >= 281.
     */
    public static byte computeDistanceTier(double dx, double dy, double dz) {
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < TIER_0_MAX) {
            return 0;
        }
        if (dist < TIER_1_MAX) {
            return 1;
        }
        if (dist < TIER_2_MAX) {
            return 2;
        }
        return 3;
    }

    /**
     * Computes vertical indicator for a waypoint: +1 (above >30 deg), -1 (below <-30 deg), 0 (level).
     */
    public static byte computeVerticalState(double dx, double dy, double dz) {
        double horizDist = Math.hypot(dx, dz);
        if (horizDist < 0.001) {
            if (dy > 2.0) {
                return ClientProtocol.VERTICAL_ABOVE;
            }
            if (dy < -2.0) {
                return ClientProtocol.VERTICAL_BELOW;
            }
            return ClientProtocol.VERTICAL_LEVEL;
        }
        double pitch = Math.atan2(dy, horizDist);
        if (pitch > VERTICAL_THRESHOLD_RAD) {
            return ClientProtocol.VERTICAL_ABOVE;
        }
        if (pitch < -VERTICAL_THRESHOLD_RAD) {
            return ClientProtocol.VERTICAL_BELOW;
        }
        return ClientProtocol.VERTICAL_LEVEL;
    }

    /**
     * Maps distanceTier (0..3) to icon size in pixels: 9, 8, 7, 6.
     */
    public static int tierToIconSize(byte tier) {
        switch (tier) {
            case 0:
                return 9;
            case 1:
                return 8;
            case 2:
                return 7;
            default:
                return 6;
        }
    }

    /**
     * Maps distanceTier (0..3) to icon alpha opacity: 1.0, 0.9, 0.8, 0.7.
     */
    public static float tierToAlpha(byte tier) {
        switch (tier) {
            case 0:
                return 1.0F;
            case 1:
                return 0.9F;
            case 2:
                return 0.8F;
            default:
                return 0.7F;
        }
    }
}
