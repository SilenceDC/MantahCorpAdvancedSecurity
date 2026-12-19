package com.mantahcorp.technology.client.climate;

import com.mantahcorp.technology.dome.DomeShape;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Which dinosaurs the player has chosen to watch on the dome sky. Client only, at most three. */
public final class DomeObservation {
    public static final int MAX = 3;
    private static final java.util.Map<java.util.UUID, List<Integer>> ROSTERS = new java.util.HashMap<>();

    public static List<Integer> selected(java.util.UUID dome) {
        return ROSTERS.computeIfAbsent(dome, key -> new ArrayList<>());
    }

    public static boolean toggle(java.util.UUID dome, int entityId) {
        var roster = selected(dome);
        if (roster.remove(Integer.valueOf(entityId))) return true;
        if (roster.size() >= MAX) return false;
        roster.add(entityId);
        return true;
    }

    private DomeObservation() {}

    public static List<Integer> selected() {
        var current = ClientDomeState.currentDome();
        return current == null ? List.of() : selected(current.id());
    }

    public static boolean isSelected(int entityId) {
        return selected().contains(entityId);
    }

    /** Adds or removes. Returns false if the list is full and the dinosaur could not be added. */
    public static boolean toggle(int entityId) {
        var current = ClientDomeState.currentDome();
        return current != null && toggle(current.id(), entityId);
    }

    public static void clear() {
        ROSTERS.clear();
    }

    /** Loaded dinosaurs inside the dome, nearest to the reference point first. */
    public static List<LivingEntity> candidates(ClientLevel level, DomeShape shape, Vec3 reference) {
        double r = shape.radius();
        AABB box = new AABB(shape.cx() - r, shape.cy(), shape.cz() - r, shape.cx() + r, shape.cy() + shape.height(), shape.cz() + r);
        List<LivingEntity> found = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity.isAlive() && JurassicRebornBridge.isDinosaur(entity)
                        && shape.contains(entity.getX(), entity.getY(), entity.getZ())));
        found.sort(Comparator.comparingDouble(entity -> entity.position().distanceToSqr(reference)));
        return found;
    }

    /** Display name without the collar marker that the tracking collar writes into the custom name. */
    public static String displayName(LivingEntity entity) {
        String species = JurassicRebornBridge.speciesName(entity);
        String name = entity.getName().getString();
        if (name.startsWith("[MC TRACKED]")) {
            String[] parts = name.split("\\|", 3);
            name = parts.length == 3 ? parts[2] : name;
        }
        if (species != null && !species.isBlank() && !name.equalsIgnoreCase(species)) {
            return name + " (" + species + ")";
        }
        return name;
    }
}
