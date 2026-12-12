package com.mantahcorp.technology.dome.climate;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Hard-coded climates used only by the Phase 1 sky prototype. They are not the real climate
 * system (presets, settings and persistence come in a later phase). Values are chosen to be
 * clearly different from vanilla so the interior/exterior difference is easy to see.
 */
public final class DebugClimate {
    /** Fog colour (0 to 1) and multipliers applied to vanilla fog start and end distances. */
    public record Preset(String name, float fogR, float fogG, float fogB, float fogNearMul, float fogFarMul) {}

    private static final Map<String, Preset> PRESETS = new LinkedHashMap<>();

    static {
        add(new Preset("tropical", 0.55F, 0.80F, 0.62F, 0.30F, 0.55F));
        add(new Preset("rainforest", 0.40F, 0.58F, 0.52F, 0.05F, 0.30F));
        add(new Preset("desert", 0.93F, 0.78F, 0.52F, 0.60F, 0.50F));
    }

    private DebugClimate() {}

    private static void add(Preset preset) {
        PRESETS.put(preset.name(), preset);
    }

    public static Preset get(String name) {
        return name == null ? null : PRESETS.get(name.toLowerCase(Locale.ROOT));
    }

    public static Preset defaultPreset() {
        return PRESETS.get("tropical");
    }

    public static String names() {
        return String.join(", ", PRESETS.keySet());
    }
}
