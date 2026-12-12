package com.mantahcorp.technology.dome;

/**
 * Geometry of a climate dome: an ellipsoid cap sitting on a flat base.
 *
 * This class has no Minecraft or client imports on purpose, so the client (rendering)
 * and the server (gameplay, later phases) can use the exact same maths and never
 * disagree about what is inside.
 *
 * Interior test relative to the base centre c:
 *   (dx / Ri)^2 + (dz / Ri)^2 + (dy / Hi)^2 < 1 and dy >= 0,  Ri = radius - 1, Hi = height - 1.
 */
public record DomeShape(double cx, double cy, double cz, double radius, double height) {
    /** Distance in blocks, measured inwards from the shell, over which the blend ramps from 0 to 1. */
    public static final double RAMP_BLOCKS = 4.0;

    public DomeShape {
        radius = Math.max(8.0, Math.min(128.0, radius));
        height = Math.max(8.0, Math.min(radius, height));
    }

    private double ri() {
        return Math.max(1.0, radius - 1.0);
    }

    private double hi() {
        return Math.max(1.0, height - 1.0);
    }

    /** Normalised distance from the centre: below 1 is inside the ellipsoid, 1 or more is outside. */
    public double normalisedDistance(double x, double y, double z) {
        double dx = (x - cx) / ri();
        double dz = (z - cz) / ri();
        double dy = (y - cy) / hi();
        return Math.sqrt(dx * dx + dz * dz + dy * dy);
    }

    public boolean contains(double x, double y, double z) {
        return y >= cy && normalisedDistance(x, y, z) < 1.0;
    }

    /**
     * Geometric blend target in [0, 1]. Exactly 0 outside the dome, above it, and below its base.
     * Rises smoothly to 1 about {@link #RAMP_BLOCKS} blocks inside the shell.
     */
    public double blendTarget(double x, double y, double z) {
        if (y < cy) {
            return 0.0;
        }
        double s = normalisedDistance(x, y, z);
        if (s >= 1.0) {
            return 0.0;
        }
        double band = RAMP_BLOCKS / Math.min(ri(), hi());
        double t = Math.max(0.0, Math.min(1.0, (1.0 - s) / band));
        return t * t * (3.0 - 2.0 * t);
    }
}
