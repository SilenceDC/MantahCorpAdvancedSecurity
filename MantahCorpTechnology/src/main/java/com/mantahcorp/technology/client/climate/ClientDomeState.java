package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.dome.climate.DebugClimate;
import net.minecraft.Util;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only state of the Phase 1 sky prototype: one virtual dome (no blocks exist), the
 * hard-coded climate it applies, which inputs are switched on, and the eased blend weight.
 *
 * Nothing here touches the world, the global weather or the time of day. With no virtual dome
 * set, every hook returns immediately and vanilla is untouched.
 */
public final class ClientDomeState {
    private static final double EASE_TAU_MS = 400.0;

    private static DomeShape dome;
    private static DebugClimate.Preset preset = DebugClimate.defaultPreset();
    private static boolean fogColorEnabled = true;
    private static boolean fogRangeEnabled = true;

    private static double smoothed;
    private static double lastTarget;
    private static long lastMillis;

    private static double hookMicrosEma;

    private ClientDomeState() {}

    public static boolean isActive() {
        return dome != null;
    }

    public static DomeShape dome() {
        return dome;
    }

    public static void setDome(DomeShape shape) {
        dome = shape;
        smoothed = 0.0;
        lastTarget = 0.0;
        lastMillis = 0L;
    }

    public static void clearDome() {
        dome = null;
        smoothed = 0.0;
        lastTarget = 0.0;
        lastMillis = 0L;
    }

    public static DebugClimate.Preset preset() {
        return preset;
    }

    public static void setPreset(DebugClimate.Preset value) {
        preset = value;
    }

    public static boolean fogColorEnabled() {
        return fogColorEnabled;
    }

    public static void setFogColorEnabled(boolean value) {
        fogColorEnabled = value;
    }

    public static boolean fogRangeEnabled() {
        return fogRangeEnabled;
    }

    public static void setFogRangeEnabled(boolean value) {
        fogRangeEnabled = value;
    }

    public static double lastTarget() {
        return lastTarget;
    }

    public static double hookMicros() {
        return hookMicrosEma;
    }

    public static void recordHookNanos(long nanos) {
        double micros = nanos / 1000.0;
        hookMicrosEma = hookMicrosEma == 0.0 ? micros : hookMicrosEma * 0.95 + micros * 0.05;
    }

    /**
     * Eased blend weight at a camera position. Exactly 0 outside, above and below the dome once the
     * ease has settled (about 1 to 2 seconds after leaving). Cheap enough to call several times a frame.
     */
    public static double weightAt(Vec3 cameraPos) {
        DomeShape shape = dome;
        if (shape == null) {
            return 0.0;
        }
        double target = shape.blendTarget(cameraPos.x, cameraPos.y, cameraPos.z);
        lastTarget = target;

        long now = Util.getMillis();
        double dtMs = lastMillis == 0L ? 0.0 : Math.min(250.0, now - lastMillis);
        lastMillis = now;

        double alpha = 1.0 - Math.exp(-dtMs / EASE_TAU_MS);
        smoothed += (target - smoothed) * alpha;
        if (smoothed < 0.002) {
            smoothed = 0.0;
        } else if (smoothed > 0.998 && target > 0.998) {
            smoothed = 1.0;
        }
        return smoothed;
    }

    public static double currentWeight() {
        return smoothed;
    }
}
