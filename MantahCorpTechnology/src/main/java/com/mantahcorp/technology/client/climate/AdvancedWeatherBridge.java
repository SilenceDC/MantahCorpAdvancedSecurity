package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;

/** Optional one-shot import on the client thread. Never call the dimension-wide weather setters. */
public record AdvancedWeatherBridge(ClimatePreset climate, WeatherMode weather) {
    public static AdvancedWeatherBridge sample(ClimatePreset current) {
        try {
            Class<?> api = Class.forName("net.antopfr.advancedweather.api.AdvancedWeatherClientAPI");
            Object value = api.getMethod("getCurrentWeather").invoke(null);
            return value instanceof Enum<?> type ? map(type.name(), current) : null;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    static AdvancedWeatherBridge map(String name, ClimatePreset current) {
        return switch (name) {
            case "SANDSTORM" -> new AdvancedWeatherBridge(ClimatePreset.DESERT, WeatherMode.STORM);
            case "BLIZZARD" -> new AdvancedWeatherBridge(ClimatePreset.ARCTIC, WeatherMode.STORM);
            case "SNOW" -> new AdvancedWeatherBridge(ClimatePreset.ARCTIC, WeatherMode.RAIN);
            case "THUNDERSTORM" -> new AdvancedWeatherBridge(
                    current == ClimatePreset.DESERT || current.snow ? ClimatePreset.RAINFOREST : current, WeatherMode.STORM);
            case "LIGHT_RAIN", "DRIZZLE", "HEAVY_RAIN", "FREEZING_RAIN", "HAIL" ->
                    new AdvancedWeatherBridge(current.snow ? ClimatePreset.RAINFOREST : current, WeatherMode.RAIN);
            case "CLEAR", "SUNNY", "CLOUDY", "OVERCAST", "WINDY", "MIST", "FOG", "DENSE_FOG" ->
                    new AdvancedWeatherBridge(current, WeatherMode.CLEAR);
            default -> null;
        };
    }
}
