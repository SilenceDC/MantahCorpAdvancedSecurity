package com.mantahcorp.technology.dome;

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
 * later needs no data migration (the first release allows one).
 */
public final class DomeSavedData extends SavedData {
    private static final String DATA_ID = "mantahcorp_climate_domes";
    private static final int DATA_VERSION = 1;
    private static final Factory<DomeSavedData> FACTORY =
            new Factory<>(DomeSavedData::new, DomeSavedData::load, null);

    public static final String STATUS_BUILDING = "BUILDING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_REMOVING = "REMOVING";

    public static final class Record {
        public final UUID id;
        public final int x;
        public final int y;
        public final int z;
        public final int radius;
        public final int height;
        public String status;
        public int placed;
        public int existing;
        public int skipped;

        public Record(UUID id, int x, int y, int z, int radius, int height, String status) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
            this.height = height;
            this.status = status;
        }
    }

    private final List<Record> domes = new ArrayList<>();

    public static DomeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    public List<Record> getDomes() {
        return domes;
    }

    public Record add(int x, int y, int z, int radius, int height) {
        Record record = new Record(UUID.randomUUID(), x, y, z, radius, height, STATUS_BUILDING);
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
            int radius = Math.max(12, Math.min(64, entry.getInt("radius")));
            int height = Math.max(8, Math.min(radius, entry.getInt("height")));
            Record record = new Record(entry.getUUID("id"), entry.getInt("x"), entry.getInt("y"), entry.getInt("z"),
                    radius, height, entry.getString("status"));
            record.placed = entry.getInt("placed");
            record.existing = entry.getInt("existing");
            record.skipped = entry.getInt("skipped");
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
            entry.putInt("x", record.x);
            entry.putInt("y", record.y);
            entry.putInt("z", record.z);
            entry.putInt("radius", record.radius);
            entry.putInt("height", record.height);
            entry.putString("status", record.status);
            entry.putInt("placed", record.placed);
            entry.putInt("existing", record.existing);
            entry.putInt("skipped", record.skipped);
            list.add(entry);
        }
        tag.put("domes", list);
        return tag;
    }
}
