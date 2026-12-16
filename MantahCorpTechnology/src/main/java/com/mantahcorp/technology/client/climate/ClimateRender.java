package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The colour and weather maths used by the sky, cloud, fog and rain hooks. Everything is blended
 * from vanilla towards the dome's climate by the eased dome weight, so outside a dome nothing changes.
 * Desert storms are sandstorms and arctic storms are blizzards: heavy haze and a tinted, short fog.
 */
public final class ClimateRender {
    private static final double GREY = 0.36;
    private static final double[] SAND = {0.80, 0.66, 0.40};
    private static final double[] SNOW_WHITE = {0.88, 0.92, 0.96};

    private ClimateRender() {}

    /** Vanilla's own day/night brightness curve: 1 at midday, 0 at night. */
    public static double dayFactor(ClientLevel level, float partialTick) {
        float value = Mth.cos(level.getTimeOfDay(partialTick) * ((float) Math.PI * 2.0F)) * 2.0F + 0.5F;
        return Mth.clamp(value, 0.0F, 1.0F);
    }

    private static double lerp(double from, double to, double weight) {
        return from + (to - from) * weight;
    }

    public static boolean sandstorm(ClientDomeState.ClientDome dome) {
        return dome.preset() == ClimatePreset.DESERT && dome.weather() == WeatherMode.STORM;
    }

    public static boolean blizzard(ClientDomeState.ClientDome dome) {
        return dome.preset().snow && dome.weather() == WeatherMode.STORM;
    }

    /** r, g, b of a base colour, greyed by rain, tinted by sand or snow storms, darkened at night. */
    private static Vec3 shade(ClientDomeState.ClientDome dome, double r, double g, double b,
                              double rain, double thunder, double day) {
        double grey = Math.min(1.0, rain * 0.65);
        r = lerp(r, GREY, grey);
        g = lerp(g, GREY, grey);
        b = lerp(b, GREY + 0.04, grey);
        double[] stormTint = sandstorm(dome) ? SAND : blizzard(dome) ? SNOW_WHITE : null;
        if (stormTint != null) {
            r = lerp(r, stormTint[0], thunder);
            g = lerp(g, stormTint[1], thunder);
            b = lerp(b, stormTint[2], thunder);
        }
        double dark = (1.0 - 0.35 * (stormTint == null ? thunder : thunder * 0.4)) * (0.07 + 0.93 * day);
        return new Vec3(r * dark, g * dark, b * dark);
    }

    // ---- Targets used by the artificial sky (no vanilla blending) ----

    private static double rainFor(ClientDomeState.ClientDome dome) {
        return dome.active() ? ClientDomeState.rainNow() : 0.0;
    }

    private static double thunderFor(ClientDomeState.ClientDome dome) {
        return dome.active() ? ClientDomeState.thunderNow() : 0.0;
    }

    private static ClimatePreset presetFor(ClientDomeState.ClientDome dome) {
        return dome.active() ? dome.preset() : ClimatePreset.TROPICAL;
    }

    public static Vec3 skyTarget(ClientLevel level, ClientDomeState.ClientDome dome, float partialTick) {
        ClimatePreset p = presetFor(dome);
        return shade(dome, p.skyR, p.skyG, p.skyB, rainFor(dome), thunderFor(dome), dayFactor(level, partialTick));
    }

    public static Vec3 horizonTarget(ClientLevel level, ClientDomeState.ClientDome dome, float partialTick) {
        ClimatePreset p = presetFor(dome);
        return shade(dome, p.fogR, p.fogG, p.fogB, rainFor(dome), thunderFor(dome), dayFactor(level, partialTick));
    }

    public static Vec3 cloudTarget(ClientLevel level, ClientDomeState.ClientDome dome, float partialTick) {
        ClimatePreset p = presetFor(dome);
        return shade(dome, p.cloudR, p.cloudG, p.cloudB, rainFor(dome), thunderFor(dome), dayFactor(level, partialTick));
    }

    // ---- Vanilla blending hooks (used when the artificial sky is off, and for fog) ----

    public static Vec3 skyColor(ClientLevel level, Vec3 vanilla, Vec3 pos, float partialTick) {
        ClientDomeState.weightAt(pos);
        double weight = ClientDomeState.climateWeight();
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (weight <= 0.0 || dome == null || !ClientDomeState.enabled("sky")) {
            return vanilla;
        }
        Vec3 target = skyTarget(level, dome, partialTick);
        return new Vec3(lerp(vanilla.x, target.x, weight), lerp(vanilla.y, target.y, weight), lerp(vanilla.z, target.z, weight));
    }

    public static Vec3 cloudColor(ClientLevel level, Vec3 vanilla, float partialTick) {
        double weight = ClientDomeState.climateWeight();
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (weight <= 0.0 || dome == null || !ClientDomeState.enabled("clouds")) {
            return vanilla;
        }
        Vec3 target = cloudTarget(level, dome, partialTick);
        return new Vec3(lerp(vanilla.x, target.x, weight), lerp(vanilla.y, target.y, weight), lerp(vanilla.z, target.z, weight));
    }

    /** Target fog colour (RGB 0 to 1) for the dome the camera is in, or null if none applies. */
    public static float[] fogColor(ClientLevel level, float partialTick) {
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (level == null || dome == null) {
            return null;
        }
        Vec3 target = horizonTarget(level, dome, partialTick);
        return new float[] {(float) target.x, (float) target.y, (float) target.z};
    }

    /** Fog distance multipliers {near, far} for the current dome, including rain and storms, or null. */
    public static float[] fogMultipliers() {
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null) {
            return null;
        }
        double rain = ClientDomeState.rainNow();
        double thunder = ClientDomeState.thunderNow();
        double near = dome.preset().fogNearMul * (1.0 - 0.3 * rain);
        double far = dome.preset().fogFarMul * (1.0 - 0.3 * rain);
        if (sandstorm(dome) || blizzard(dome)) {
            near *= lerp(1.0, 0.1, thunder);
            far *= lerp(1.0, 0.35, thunder);
        }
        return new float[] {(float) near, (float) far};
    }

    public static float rainLevel(float vanilla) {
        double weight = ClientDomeState.climateWeight();
        if (weight <= 0.0 || !ClientDomeState.enabled("rain")) {
            return vanilla;
        }
        return (float) lerp(vanilla, ClientDomeState.rainNow(), weight);
    }

    public static float thunderLevel(float vanilla) {
        double weight = ClientDomeState.climateWeight();
        if (weight <= 0.0 || !ClientDomeState.enabled("rain")) {
            return vanilla;
        }
        return (float) lerp(vanilla, ClientDomeState.thunderNow(), weight);
    }
}
