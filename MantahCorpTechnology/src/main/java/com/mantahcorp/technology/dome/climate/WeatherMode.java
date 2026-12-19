package com.mantahcorp.technology.dome.climate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Weather inside a dome. It only ever affects what is drawn inside the dome. */
public enum WeatherMode {
    CLEAR("clear", 0.0F, 0.0F),
    RAIN("rain", 0.85F, 0.0F),
    STORM("storm", 1.0F, 1.0F),
    LIVE("live", 0.0F, 0.0F);

    public final String id;
    public final float rain;
    public final float thunder;

    WeatherMode(String id, float rain, float thunder) {
        this.id = id;
        this.rain = rain;
        this.thunder = thunder;
    }

    public static WeatherMode byName(String name) {
        if (name != null) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (WeatherMode mode : values()) {
                if (mode.id.equals(lower)) {
                    return mode;
                }
            }
        }
        return null;
    }

    public static WeatherMode byOrdinal(int ordinal) {
        WeatherMode[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, ordinal))];
    }

    public static List<String> names() {
        List<String> names = new ArrayList<>();
        for (WeatherMode mode : values()) {
            names.add(mode.id);
        }
        return names;
    }
}
