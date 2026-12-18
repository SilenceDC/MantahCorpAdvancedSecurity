package com.mantahcorp.technology.dome;

import com.mantahcorp.technology.dome.climate.ClimatePreset;
import com.mantahcorp.technology.dome.climate.WeatherMode;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Per-dimension record of the climate domes that exist. Kept in its own file so it can never
 * affect the paddock data. Domes are stored in a list keyed by id, so allowing more than one
 * lets old worlds load with their original dome identity.
 *
 * Older saves have no climate fields; they load with the defaults (tropical, clear, active, artificial sky on).
 */
public final class DomeSavedData extends SavedData {
    public static final int LIMIT = 16;
    public static final int NAME_LENGTH = 24;
    private static final String DATA_ID = "mantahcorp_climate_domes";
    private static final int DATA_VERSION = 3;
    private static final int MAX_SIZE = 128;
    private static final Factory<DomeSavedData> FACTORY =
            new Factory<>(DomeSavedData::new, DomeSavedData::load, null);

    public static final String STATUS_BUILDING = "BUILDING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_REMOVING = "REMOVING";

    public static final class Record {
        public final UUID id;
        public String name;
        public final int x;
        public final int y;
        public final int z;
        public final int radius;
        public final int height;
        public String status;
        public int placed;
        public int existing;
        public int skipped;
        /** Who built the dome. May control its climate. Null for domes saved before owners were recorded. */
        public UUID owner;
        public String preset = ClimatePreset.TROPICAL.id;
        public String weather = WeatherMode.CLEAR.id;
        public boolean active = true;
        /** Artificial sky: when on, the inside shows a sky with clouds and hides the outside; when off the dome is plain glass. */
        public boolean sky = true;
        public int wind;
        public int breaches;

        public Record(UUID id, int x, int y, int z, int radius, int height, String status) {
            this.id = id;
            this.name = "Dome " + id.toString().substring(0, 8);
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
            this.height = height;
            this.status = status;
        }

        public ClimatePreset presetEnum() {
            ClimatePreset value = ClimatePreset.byName(preset);
            return value == null ? ClimatePreset.TROPICAL : value;
        }

        public WeatherMode weatherEnum() {
            WeatherMode value = WeatherMode.byName(weather);
            return value == null ? WeatherMode.CLEAR : value;
        }
    }

    private final List<Record> domes = new ArrayList<>();

    public static DomeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    public List<Record> getDomes() {
        return domes;
    }

    public Record add(int x, int y, int z, int radius, int height, UUID owner) {
        Record record = new Record(UUID.randomUUID(), x, y, z, radius, height, STATUS_BUILDING);
        record.owner = owner;
        domes.add(record);
        setDirty();
        return record;
    }

    public void remove(UUID id) {
        domes.removeIf(record -> record.id.equals(id));
        setDirty();
    }

    public Record find(UUID id) {
        for (Record record : domes) {
            if (record.id.equals(id)) {
                return record;
            }
        }
        return null;
    }

    public void touch() {
        setDirty();
    }

    public static DomeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DomeSavedData data = new DomeSavedData();
        ListTag list = tag.getList("domes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("id")) {
                continue;
            }
            int radius = Math.max(12, Math.min(MAX_SIZE, entry.getInt("radius")));
            int height = Math.max(8, Math.min(radius, entry.getInt("height")));
            Record record = new Record(entry.getUUID("id"), entry.getInt("x"), entry.getInt("y"), entry.getInt("z"),
                    radius, height, entry.getString("status"));
            if (!entry.getString("name").isBlank()) {
                String name = entry.getString("name");
                record.name = name.substring(0, Math.min(NAME_LENGTH, name.length()));
            }
            record.placed = entry.getInt("placed");
            record.existing = entry.getInt("existing");
            record.skipped = entry.getInt("skipped");
            if (entry.hasUUID("owner")) {
                record.owner = entry.getUUID("owner");
            }
            if (entry.contains("preset")) {
                record.preset = entry.getString("preset");
            }
            if (entry.contains("weather")) {
                record.weather = entry.getString("weather");
            }
            if (entry.contains("active")) {
                record.active = entry.getBoolean("active");
            }
            record.breaches = Math.max(0, entry.getInt("breaches"));
            record.wind = Math.clamp(entry.getInt("wind"), 0, 360);
            if (entry.contains("sky")) {
                record.sky = entry.getBoolean("sky");
            }
            data.domes.add(record);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("dataVersion", DATA_VERSION);
        ListTag list = new ListTag();
        for (Record record : domes) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", record.id);
            entry.putString("name", record.name);
            entry.putInt("x", record.x);
            entry.putInt("y", record.y);
            entry.putInt("z", record.z);
            entry.putInt("radius", record.radius);
            entry.putInt("height", record.height);
            entry.putString("status", record.status);
            entry.putInt("placed", record.placed);
            entry.putInt("existing", record.existing);
            entry.putInt("skipped", record.skipped);
            if (record.owner != null) {
                entry.putUUID("owner", record.owner);
            }
            entry.putString("preset", record.preset);
            entry.putString("weather", record.weather);
            entry.putBoolean("active", record.active);
            entry.putBoolean("sky", record.sky);
            entry.putInt("wind", record.wind);
            entry.putInt("breaches", record.breaches);
            list.add(entry);
        }
        tag.put("domes", list);
        return tag;
    }
}
