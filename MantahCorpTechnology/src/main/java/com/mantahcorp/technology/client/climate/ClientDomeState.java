package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import com.mantahcorp.technology.network.DomeSyncPayload;
import net.minecraft.Util;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side picture of the domes (synced from the server) plus an optional virtual dome from
 * /domedebug, and the eased blend weight between vanilla and the dome's climate.
 *
 * Nothing here touches the world, the global weather or the time of day. With no dome known, every
 * hook returns immediately. With a weight of 0 (outside, above or below a dome) vanilla is untouched.
 */
public final class ClientDomeState {
    public record ClientDome(UUID id, String name, DomeShape shape, ClimatePreset preset, WeatherMode weather,
                             boolean active, boolean ready, boolean sky, int wind, int breaches) {
        /** Convenience for the debug command: artificial sky on. */
        public ClientDome(UUID id, DomeShape shape, ClimatePreset preset, WeatherMode weather, boolean active, boolean ready) {
            this(id, "Test dome", shape, preset, weather, active, ready, true, 0, 0);
        }
    }

    private static final double EASE_TAU_MS = 400.0;
    private static final double WEATHER_TAU_MS = 1800.0;

    private static List<ClientDome> synced = List.of();
    private static ClientDome virtual;
    /**
     * Inputs that are switched off. "particlerain" starts switched off (experimental Particle Rain mode).
     * "hud" starts switched off: the flat on-screen dinosaur panels are replaced by the big screen in the sky.
     */
    private static final Set<String> disabled = new HashSet<>();
    private static int syncVersion;

    static {
        disabled.add("particlerain");
        disabled.add("hud");
    }

    private static ClientDome current;
    private static ClientDome liveSource;
    private static long nextSample;
    private static ClientDome liveResult;

    private static ClientDome resolve(ClientDome source) {
        if (source.weather() != WeatherMode.LIVE) return source;
        long now = Util.getMillis();
        if (source != liveSource || now >= nextSample) {
            liveSource = source;
            nextSample = now + 1000;
            AdvancedWeatherBridge sample = AdvancedWeatherBridge.sample(source.preset());
            liveResult = new ClientDome(source.id(), source.name(), source.shape(),
                    sample == null ? source.preset() : sample.climate(),
                    sample == null ? WeatherMode.CLEAR : sample.weather(),
                    source.active(), source.ready(), source.sky(), source.wind(), source.breaches());
        }
        return liveResult;
    }
    private static double smoothed;
    private static double lastTarget;
    private static double rainNow;
    private static double thunderNow;
    private static long lastMillis;
    private static double hookMicrosEma;

    private ClientDomeState() {}

    // ---- State from the server and from /domedebug ----

    public static void applySync(DomeSyncPayload payload) {
        List<ClientDome> list = new ArrayList<>();
        for (DomeSyncPayload.Entry entry : payload.domes()) {
            DomeShape shape = new DomeShape(entry.x() + 0.5, entry.y(), entry.z() + 0.5, entry.radius(), entry.height());
            list.add(new ClientDome(entry.id(), entry.name(), shape, ClimatePreset.byOrdinal(entry.preset()),
                    WeatherMode.byOrdinal(entry.weather()), entry.active(), entry.ready(), entry.sky(), entry.wind(), entry.breaches()));
        }
        synced = list;
        syncVersion++;
        if (list.isEmpty() && virtual == null) {
            reset();
        }
    }

    public static int syncVersion() {
        return syncVersion;
    }

    public static List<ClientDome> domes() { return List.copyOf(synced); }

    public static ClientDome firstSynced() {
        return synced.isEmpty() ? null : synced.get(0);
    }

    public static void setVirtual(ClientDome dome) {
        virtual = dome;
        reset();
    }

    public static ClientDome virtualDome() {
        return virtual;
    }

    public static boolean enabled(String input) {
        return !disabled.contains(input);
    }

    public static void setEnabled(String input, boolean enabled) {
        if (enabled) {
            disabled.remove(input);
        } else {
            disabled.add(input);
        }
    }

    private static void reset() {
        current = null;
        smoothed = 0.0;
        lastTarget = 0.0;
        rainNow = 0.0;
        thunderNow = 0.0;
        lastMillis = 0L;
    }

    // ---- Per-frame queries ----

    /** Cheap check used by every hook so that with no dome known they return at once. */
    public static boolean hasAnyDome() {
        return virtual != null || !synced.isEmpty();
    }

    /**
     * Updates and returns the eased presence weight at a camera position: exactly 0 outside, above and
     * below the dome once the ease has settled (about 1 to 2 seconds after leaving).
     */
    public static double weightAt(Vec3 cameraPos) {
        if (!hasAnyDome()) {
            if (smoothed != 0.0 || current != null) {
                reset();
            }
            return 0.0;
        }
        ClientDome best = null;
        double bestTarget = 0.0;
        if (virtual != null) {
            double target = virtual.shape().blendTarget(cameraPos.x, cameraPos.y, cameraPos.z);
            if (target > bestTarget) {
                best = virtual;
                bestTarget = target;
            }
        }
        for (ClientDome dome : synced) {
            if (!dome.ready()) {
                continue;
            }
            double target = dome.shape().blendTarget(cameraPos.x, cameraPos.y, cameraPos.z);
            if (target > bestTarget) {
                best = dome;
                bestTarget = target;
            }
        }
        lastTarget = bestTarget;
        if (best != null) {
            if (current != null && !current.id().equals(best.id())) reset();
            current = resolve(best);
        }

        long now = Util.getMillis();
        double dtMs = lastMillis == 0L ? 0.0 : Math.min(250.0, now - lastMillis);
        lastMillis = now;
        if (dtMs > 0.0) {
            double alpha = 1.0 - Math.exp(-dtMs / EASE_TAU_MS);
            smoothed += (bestTarget - smoothed) * alpha;
            if (smoothed < 0.002) {
                smoothed = 0.0;
            } else if (smoothed > 0.998 && bestTarget > 0.998) {
                smoothed = 1.0;
            }
            double rainTarget = current != null ? current.weather().rain : 0.0;
            double thunderTarget = current != null ? current.weather().thunder : 0.0;
            double weatherAlpha = 1.0 - Math.exp(-dtMs / WEATHER_TAU_MS);
            rainNow += (rainTarget - rainNow) * weatherAlpha;
            thunderNow += (thunderTarget - thunderNow) * weatherAlpha;
            if (smoothed == 0.0 && bestTarget == 0.0) {
                current = null;
            }
        }
        return smoothed;
    }

    /** Presence weight of whichever dome the camera is in, whether or not its climate is switched on. */
    public static double presenceWeight() {
        return smoothed;
    }

    /** Weight of the dome climate. 0 when the dome's climate is switched off. */
    public static double climateWeight() {
        return current != null && current.active() ? smoothed : 0.0;
    }

    public static ClientDome currentDome() {
        return current;
    }

    public static double lastTarget() {
        return lastTarget;
    }

    public static double rainNow() {
        return rainNow;
    }

    public static double thunderNow() {
        return thunderNow;
    }

    public static double hookMicros() {
        return hookMicrosEma;
    }

    public static void recordHookNanos(long nanos) {
        double micros = nanos / 1000.0;
        hookMicrosEma = hookMicrosEma == 0.0 ? micros : hookMicrosEma * 0.95 + micros * 0.05;
    }
}
