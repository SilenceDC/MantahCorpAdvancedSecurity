package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import com.mantahcorp.technology.dome.DomeShape;

/** Run with java -ea after compiling against the mod classes. No game client required. */
public class DomeChecks {
    public static void main(String[] args) {
        for (ClimatePreset preset : ClimatePreset.values()) {
            assert AdvancedWeatherBridge.map("SANDSTORM", preset).equals(
                    new AdvancedWeatherBridge(ClimatePreset.DESERT, WeatherMode.STORM));
            assert AdvancedWeatherBridge.map("BLIZZARD", preset).equals(
                    new AdvancedWeatherBridge(ClimatePreset.ARCTIC, WeatherMode.STORM));
            assert AdvancedWeatherBridge.map("CLEAR", preset).climate() == preset;
            assert AdvancedWeatherBridge.map("UNKNOWN", preset) == null;
            assert AdvancedWeatherBridge.sample(preset) == null : "Expected a classpath without Advanced Weather";
        }
        for (int r : new int[]{8, 32, 128}) {
            DomeShape shape = new DomeShape(0, 64, 0, r, r);
            assert shape.contains(r - 1.01, 64, 0);
            assert !shape.contains(r - 1, 64, 0);
            assert !shape.contains(0, 63.99, 0);
            assert !shape.contains(0, 64 + r, 0);
            assert shape.ceilingAt(0, 0) == 64 + r - 1;
        }
        System.out.println("Storm mapping, absent API and dome boundaries passed");
    }
}
