package com.mantahcorp.technology.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** World-persistent paddock polygons and registered security-camera positions. */
public final class PaddockSavedData extends SavedData {
    private static final String DATA_ID = "mantahcorp_paddock_security";
    private static final Factory<PaddockSavedData> FACTORY =
            new Factory<>(PaddockSavedData::new, PaddockSavedData::load, null);

    private final Map<String, Paddock> paddocks = new LinkedHashMap<>();
    private final Set<BlockPos> cameras = new LinkedHashSet<>();

    public static PaddockSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    public boolean addCorner(String name, BlockPos pos) {
        String key = key(name);
        Paddock existing = paddocks.get(key);
        List<BlockPos> points = existing == null ? new ArrayList<>() : new ArrayList<>(existing.corners());
        if (existing != null && existing.active()) {
            points.clear();
        }
        if (points.size() >= 16 || points.stream().anyMatch(point -> point.equals(pos))) return false;
        points.add(pos.immutable());
        paddocks.put(key, new Paddock(cleanName(name), points, false));
        setDirty();
        return true;
    }

    public boolean finalizePaddock(String name) {
        String key = key(name);
        Paddock paddock = paddocks.get(key);
        if (paddock == null || paddock.corners().size() < 3) return false;
        paddocks.put(key, new Paddock(paddock.name(), paddock.corners(), true));
        setDirty();
        return true;
    }

    public int clearPaddock(String name) {
        Paddock removed = paddocks.remove(key(name));
        setDirty();
        return removed == null ? 0 : removed.corners().size();
    }

    public List<Paddock> getActivePaddocks() {
        return paddocks.values().stream().filter(Paddock::active).toList();
    }

    public Paddock findPaddockForCamera(BlockPos cameraPos) {
        List<Paddock> active = getActivePaddocks();
        for (Paddock paddock : active) {
            if (paddock.contains(cameraPos)) return paddock;
        }
        Paddock best = null;
        double bestDistance = 24.0D * 24.0D;
        for (Paddock paddock : active) {
            double distance = paddock.distanceToBoundarySqr(cameraPos);
            if (distance <= bestDistance) {
                best = paddock;
                bestDistance = distance;
            }
        }
        return best;
    }

    public void registerCamera(BlockPos pos) {
        if (cameras.add(pos.immutable())) setDirty();
    }

    public void unregisterCamera(BlockPos pos) {
        if (cameras.remove(pos)) setDirty();
    }

    public List<BlockPos> getCameras() {
        return cameras.stream().map(BlockPos::immutable).toList();
    }

    private static String key(String name) {
        return cleanName(name).toLowerCase(Locale.ROOT);
    }

    private static String cleanName(String name) {
        String cleaned = name == null ? "Paddock" : name.trim();
        if (cleaned.isEmpty()) cleaned = "Paddock";
        return cleaned.length() > 32 ? cleaned.substring(0, 32) : cleaned;
    }

    public static PaddockSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        PaddockSavedData data = new PaddockSavedData();
        ListTag paddockTags = tag.getList("paddocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < paddockTags.size(); i++) {
            CompoundTag entry = paddockTags.getCompound(i);
            String name = entry.getString("name");
            ListTag cornerTags = entry.getList("corners", Tag.TAG_COMPOUND);
            List<BlockPos> corners = new ArrayList<>();
            for (int j = 0; j < cornerTags.size(); j++) {
                CompoundTag corner = cornerTags.getCompound(j);
                corners.add(new BlockPos(corner.getInt("x"), corner.getInt("y"), corner.getInt("z")));
            }
            if (!name.isBlank() && !corners.isEmpty()) {
                data.paddocks.put(key(name), new Paddock(name, corners, entry.getBoolean("active")));
            }
        }
        ListTag cameraTags = tag.getList("cameras", Tag.TAG_COMPOUND);
        for (int i = 0; i < cameraTags.size(); i++) {
            CompoundTag camera = cameraTags.getCompound(i);
            data.cameras.add(new BlockPos(camera.getInt("x"), camera.getInt("y"), camera.getInt("z")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag paddockTags = new ListTag();
        for (Paddock paddock : paddocks.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", paddock.name());
            entry.putBoolean("active", paddock.active());
            ListTag cornerTags = new ListTag();
            for (BlockPos pos : paddock.corners()) {
                CompoundTag corner = new CompoundTag();
                corner.putInt("x", pos.getX());
                corner.putInt("y", pos.getY());
                corner.putInt("z", pos.getZ());
                cornerTags.add(corner);
            }
            entry.put("corners", cornerTags);
            paddockTags.add(entry);
        }
        tag.put("paddocks", paddockTags);

        ListTag cameraTags = new ListTag();
        for (BlockPos pos : cameras) {
            CompoundTag camera = new CompoundTag();
            camera.putInt("x", pos.getX());
            camera.putInt("y", pos.getY());
            camera.putInt("z", pos.getZ());
            cameraTags.add(camera);
        }
        tag.put("cameras", cameraTags);
        return tag;
    }

    public record Paddock(String name, List<BlockPos> corners, boolean active) {
        public Paddock {
            corners = List.copyOf(corners);
        }

        public boolean contains(BlockPos pos) {
            if (corners.size() < 3) return false;
            double x = pos.getX() + 0.5D;
            double z = pos.getZ() + 0.5D;
            boolean inside = false;
            for (int i = 0, j = corners.size() - 1; i < corners.size(); j = i++) {
                BlockPos a = corners.get(i);
                BlockPos b = corners.get(j);
                double ax = a.getX() + 0.5D;
                double az = a.getZ() + 0.5D;
                double bx = b.getX() + 0.5D;
                double bz = b.getZ() + 0.5D;
                if ((az > z) != (bz > z)
                        && x < (bx - ax) * (z - az) / (bz - az) + ax) {
                    inside = !inside;
                }
            }
            return inside;
        }

        public double distanceToBoundarySqr(BlockPos pos) {
            double px = pos.getX() + 0.5D;
            double pz = pos.getZ() + 0.5D;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < corners.size(); i++) {
                BlockPos a = corners.get(i);
                BlockPos b = corners.get((i + 1) % corners.size());
                double ax = a.getX() + 0.5D;
                double az = a.getZ() + 0.5D;
                double dx = b.getX() - a.getX();
                double dz = b.getZ() - a.getZ();
                double length = dx * dx + dz * dz;
                double t = length == 0 ? 0 : Math.max(0, Math.min(1,
                        ((px - ax) * dx + (pz - az) * dz) / length));
                double ex = px - (ax + t * dx);
                double ez = pz - (az + t * dz);
                best = Math.min(best, ex * ex + ez * ez);
            }
            return best;
        }
    }
}
