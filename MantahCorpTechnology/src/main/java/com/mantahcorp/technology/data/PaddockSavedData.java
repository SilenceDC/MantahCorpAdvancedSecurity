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
import java.util.UUID;

/** World-persistent paddock polygons and registered security-camera positions. */
public final class PaddockSavedData extends SavedData {
    private static final String DATA_ID = "mantahcorp_paddock_security";
    private static final int MAX_SECURITY_NETWORK_BLOCKS = 64;
    private static final int MAX_SECURITY_NETWORK_SPAN = 7;
    private static final Factory<PaddockSavedData> FACTORY =
            new Factory<>(PaddockSavedData::new, PaddockSavedData::load, null);

    private final Map<String, Paddock> paddocks = new LinkedHashMap<>();
    private final Set<BlockPos> cameras = new LinkedHashSet<>();
    private final Map<BlockPos, Set<BlockPos>> networkLinks = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> pendingConnectorAnchors = new LinkedHashMap<>();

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


    public void beginConnectorLink(UUID player, BlockPos monitor) {
        pendingConnectorAnchors.put(player, monitor.immutable());
        setDirty();
    }
    public BlockPos getConnectorAnchor(UUID player) {
        BlockPos pos = pendingConnectorAnchors.get(player);
        return pos == null ? null : pos.immutable();
    }
    public void clearConnectorAnchor(UUID player) {
        if (pendingConnectorAnchors.remove(player) != null) setDirty();
    }
    public boolean connectSecurityNode(UUID player, BlockPos target) {
        BlockPos anchor = pendingConnectorAnchors.get(player);
        if (anchor == null || anchor.equals(target)
                || Math.abs(anchor.getY() - target.getY()) > 8) return false;

        Set<BlockPos> combined = new LinkedHashSet<>(getConnectedSecurityNodes(anchor));
        combined.addAll(getConnectedSecurityNodes(target));
        combined.add(anchor.immutable());
        combined.add(target.immutable());
        if (!isWithinSecurityNetworkBounds(combined)) return false;

        networkLinks.computeIfAbsent(anchor.immutable(), ignored -> new LinkedHashSet<>()).add(target.immutable());
        networkLinks.computeIfAbsent(target.immutable(), ignored -> new LinkedHashSet<>()).add(anchor.immutable());
        pendingConnectorAnchors.remove(player);
        setDirty();
        return true;
    }

    public Set<BlockPos> getConnectedSecurityNodes(BlockPos start) {
        Set<BlockPos> visited = new LinkedHashSet<>();
        List<BlockPos> queue = new ArrayList<>();
        queue.add(start.immutable());
        for (int i = 0; i < queue.size() && i < MAX_SECURITY_NETWORK_BLOCKS; i++) {
            BlockPos current = queue.get(i);
            if (!visited.add(current)) continue;
            for (BlockPos next : networkLinks.getOrDefault(current, Set.of())) {
                if (!visited.contains(next) && queue.size() < MAX_SECURITY_NETWORK_BLOCKS) {
                    queue.add(next);
                }
            }
        }
        return Set.copyOf(visited);
    }

    /** Automatically daisy-chain adjacent monitors inside one horizontal 8x8 footprint. */
    public void connectAdjacentMonitors(ServerLevel level, BlockPos pos) {
        for (int[] direction : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            BlockPos neighbor = pos.offset(direction[0], 0, direction[1]);
            if (!level.hasChunkAt(neighbor)
                    || !level.getBlockState(neighbor).is(com.mantahcorp.technology.block.ModBlocks.SECURITY_MONITOR.get())) {
                continue;
            }

            Set<BlockPos> component = new LinkedHashSet<>(getConnectedSecurityNodes(neighbor));
            component.add(pos.immutable());
            if (!isWithinSecurityNetworkBounds(component)) continue;

            networkLinks.computeIfAbsent(pos.immutable(), ignored -> new LinkedHashSet<>()).add(neighbor.immutable());
            networkLinks.computeIfAbsent(neighbor.immutable(), ignored -> new LinkedHashSet<>()).add(pos.immutable());
            setDirty();
        }
    }

    private static boolean isWithinSecurityNetworkBounds(Set<BlockPos> nodes) {
        if (nodes.isEmpty() || nodes.size() > MAX_SECURITY_NETWORK_BLOCKS) return false;
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos node : nodes) {
            minX = Math.min(minX, node.getX());
            maxX = Math.max(maxX, node.getX());
            minZ = Math.min(minZ, node.getZ());
            maxZ = Math.max(maxZ, node.getZ());
        }
        return maxX - minX <= MAX_SECURITY_NETWORK_SPAN
                && maxZ - minZ <= MAX_SECURITY_NETWORK_SPAN;
    }

    public List<BlockPos> getLinkedMonitors(BlockPos device, ServerLevel level) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos candidate : getConnectedSecurityNodes(device)) {
            if (level.hasChunkAt(candidate)
                    && level.getBlockState(candidate).is(com.mantahcorp.technology.block.ModBlocks.SECURITY_MONITOR.get()))
                result.add(candidate.immutable());
        }
        return result;
    }
    /** Automatically daisy-chain adjacent monitors, capped to an 8x8 footprint. */
    public void connectAdjacentMonitors(ServerLevel level, BlockPos pos) {
        for (int dx=-1; dx<=1; dx++) for (int dy=-1; dy<=1; dy++) for (int dz=-1; dz<=1; dz++) {
            if (dx==0 && dy==0 && dz==0) continue;
            if (Math.abs(dx)+Math.abs(dz)!=1) continue;
            BlockPos neighbor=pos.offset(dx,dy,dz);
            if (!level.hasChunkAt(neighbor) || !level.getBlockState(neighbor).is(com.mantahcorp.technology.block.ModBlocks.SECURITY_MONITOR.get())) continue;
            Set<BlockPos> component=getConnectedSecurityNodes(neighbor);
            int minX=pos.getX(),maxX=pos.getX(),minZ=pos.getZ(),maxZ=pos.getZ();
            for(BlockPos member:component){minX=Math.min(minX,member.getX());maxX=Math.max(maxX,member.getX());minZ=Math.min(minZ,member.getZ());maxZ=Math.max(maxZ,member.getZ());}
            if(maxX-minX>7||maxZ-minZ>7)continue;
            networkLinks.computeIfAbsent(pos.immutable(),ignored->new LinkedHashSet<>()).add(neighbor.immutable());
            networkLinks.computeIfAbsent(neighbor.immutable(),ignored->new LinkedHashSet<>()).add(pos.immutable());
            setDirty();
        }
    }

    public void unregisterSecurityNode(BlockPos pos) {
        boolean changed = networkLinks.remove(pos) != null;
        for (Set<BlockPos> links : networkLinks.values()) changed |= links.remove(pos);
        changed |= cameras.remove(pos);
        if (changed) setDirty();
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

        ListTag linkTags = tag.getList("securityLinks", Tag.TAG_COMPOUND);
        for (int i = 0; i < linkTags.size(); i++) {
            CompoundTag entry = linkTags.getCompound(i);
            BlockPos from = new BlockPos(entry.getInt("fx"), entry.getInt("fy"), entry.getInt("fz"));
            BlockPos to = new BlockPos(entry.getInt("tx"), entry.getInt("ty"), entry.getInt("tz"));
            data.networkLinks.computeIfAbsent(from, ignored -> new LinkedHashSet<>()).add(to);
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

        ListTag linkTags = new ListTag();
        for (Map.Entry<BlockPos, Set<BlockPos>> entry : networkLinks.entrySet()) {
            for (BlockPos target : entry.getValue()) {
                CompoundTag link = new CompoundTag();
                link.putInt("fx", entry.getKey().getX()); link.putInt("fy", entry.getKey().getY()); link.putInt("fz", entry.getKey().getZ());
                link.putInt("tx", target.getX()); link.putInt("ty", target.getY()); link.putInt("tz", target.getZ());
                linkTags.add(link);
            }
        }
        tag.put("securityLinks", linkTags);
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
