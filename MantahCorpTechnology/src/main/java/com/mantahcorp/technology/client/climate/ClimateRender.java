package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.climate.ClimatePreset;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The colour and weather maths used by the sky, cloud, fog and rain hooks. Everything is blended
 * from vanilla towards the dome's climate by the eased dome weight, so outside a dome nothing changes.
 */
public final class ClimateRender {
    private static final double GREY = 0.36;

    private ClimateRender() {}

    /** Vanilla's own day/night brightness curve: 1 at midday, 0 at night. */
    private static double dayFactor(ClientLevel level, float partialTick) {
        float value = Mth.cos(level.getTimeOfDay(partialTick) * ((float) Math.PI * 2.0F)) * 2.0F + 0.5F;
        return Mth.clamp(value, 0.0F, 1.0F);
    }

    private static double lerp(double from, double to, double weight) {
        return from + (to - from) * weight;
    }

    private static Vec3 shade(double r, double g, double b, double rain, double thunder, double day) {
        double grey = Math.min(1.0, rain * 0.65);
        r = lerp(r, GREY, grey);
        g = lerp(g, GREY, grey);
        b = lerp(b, GREY + 0.04, grey);
        double dark = (1.0 - 0.35 * thunder) * (0.07 + 0.93 * day);
        return new Vec3(r * dark, g * dark, b * dark);
    }

    public static Vec3 skyColor(ClientLevel level, Vec3 vanilla, Vec3 pos, float partialTick) {
        ClientDomeState.weightAt(pos);
        double weight = ClientDomeState.climateWeight();
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (weight <= 0.0 || dome == null || !ClientDomeState.enabled("sky")) {
            return vanilla;
        }
        ClimatePreset p = dome.preset();
        Vec3 target = shade(p.skyR, p.skyG, p.skyB, ClientDomeState.rainNow(), ClientDomeState.thunderNow(),
                dayFactor(level, partialTick));
        return new Vec3(lerp(vanilla.x, target.x, weight), lerp(vanilla.y, target.y, weight), lerp(vanilla.z, target.z, weight));
    }

    public static Vec3 cloudColor(ClientLevel level, Vec3 vanilla, float partialTick) {
        double weight = ClientDomeState.climateWeight();
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (weight <= 0.0 || dome == null || !ClientDomeState.enabled("clouds")) {
            return vanilla;
        }
        ClimatePreset p = dome.preset();
        Vec3 target = shade(p.cloudR, p.cloudG, p.cloudB, ClientDomeState.rainNow(), ClientDomeState.thunderNow(),
                dayFactor(level, partialTick));
        return new Vec3(lerp(vanilla.x, target.x, weight), lerp(vanilla.y, target.y, weight), lerp(vanilla.z, target.z, weight));
    }

    /** Target fog colour (RGB 0 to 1) for the dome the camera is in, or null if none applies. */
    public static float[] fogColor(ClientLevel level, float partialTick) {
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (level == null || dome == null) {
            return null;
        }
        ClimatePreset p = dome.preset();
        Vec3 target = shade(p.fogR, p.fogG, p.fogB, ClientDomeState.rainNow(), ClientDomeState.thunderNow(),
                dayFactor(level, partialTick));
        return new float[] {(float) target.x, (float) target.y, (float) target.z};
    }

    /** Fog distance multipliers {near, far} for the current dome, already including rain, or null. */
    public static float[] fogMultipliers() {
        ClientDomeState.ClientDome dome = ClientDomeState.currentDome();
        if (dome == null) {
            return null;
        }
        float rainShrink = (float) (1.0 - 0.3 * ClientDomeState.rainNow());
        return new float[] {dome.preset().fogNearMul * rainShrink, dome.preset().fogFarMul * rainShrink};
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
