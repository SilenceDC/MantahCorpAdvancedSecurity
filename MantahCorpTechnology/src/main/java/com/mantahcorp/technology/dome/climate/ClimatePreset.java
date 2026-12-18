package com.mantahcorp.technology.dome.climate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The climates a dome can have. This is plain data (no Minecraft imports) so the server can store
 * and sync it and the client can render it. Colours are 0 to 1 RGB.
 */
public enum ClimatePreset {
    TROPICAL("tropical", 0.50F, 0.78F, 0.96F, 0.62F, 0.84F, 0.70F, 0.96F, 0.98F, 0.99F, 0.30F, 0.60F, false),
    RAINFOREST("rainforest", 0.36F, 0.62F, 0.54F, 0.40F, 0.60F, 0.52F, 0.72F, 0.80F, 0.78F, 0.10F, 0.35F, false),
    DESERT("desert", 0.90F, 0.78F, 0.55F, 0.93F, 0.80F, 0.55F, 1.00F, 0.93F, 0.80F, 0.60F, 0.55F, false),
    ARCTIC("arctic", 0.70F, 0.82F, 0.96F, 0.85F, 0.92F, 1.00F, 0.95F, 0.97F, 1.00F, 0.30F, 0.50F, true);

    public final String id;
    public final float skyR;
    public final float skyG;
    public final float skyB;
    public final float fogR;
    public final float fogG;
    public final float fogB;
    public final float cloudR;
    public final float cloudG;
    public final float cloudB;
    public final float fogNearMul;
    public final float fogFarMul;
    /** True if precipitation falls as snow instead of rain. */
    public final boolean snow;

    ClimatePreset(String id, float skyR, float skyG, float skyB, float fogR, float fogG, float fogB,
                  float cloudR, float cloudG, float cloudB, float fogNearMul, float fogFarMul, boolean snow) {
        this.id = id;
        this.skyR = skyR;
        this.skyG = skyG;
        this.skyB = skyB;
        this.fogR = fogR;
        this.fogG = fogG;
        this.fogB = fogB;
        this.cloudR = cloudR;
        this.cloudG = cloudG;
        this.cloudB = cloudB;
        this.fogNearMul = fogNearMul;
        this.fogFarMul = fogFarMul;
        this.snow = snow;
    }

    public static ClimatePreset byName(String name) {
        if (name != null) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (ClimatePreset preset : values()) {
                if (preset.id.equals(lower)) {
                    return preset;
                }
            }
        }
        return null;
    }

    public static ClimatePreset byOrdinal(int ordinal) {
        ClimatePreset[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, ordinal))];
    }

    public static List<String> names() {
        List<String> names = new ArrayList<>();
        for (ClimatePreset preset : values()) {
            names.add(preset.id);
        }
        return names;
    }
}
