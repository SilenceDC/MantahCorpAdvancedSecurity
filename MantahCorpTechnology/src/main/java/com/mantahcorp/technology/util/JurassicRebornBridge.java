package com.mantahcorp.technology.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.lang.reflect.Method;

/**
 * Small, version-pinned bridge to Jurassic Reborn 1.4.2.
 * Reflection is deliberate: this avoids copying or shading Jurassic Reborn classes into this mod.
 */
public final class JurassicRebornBridge {
    private static final String DINO_CLASS = "net.vit.jurassicreborn.common.entities.DinosaurEntity";

    private JurassicRebornBridge() {}

    public static boolean isDinosaur(Entity entity) {
        if (entity == null) return false;
        try {
            ClassLoader loader = entity.getClass().getClassLoader();
            Class<?> dinosaurClass = Class.forName(DINO_CLASS, false, loader);
            return dinosaurClass.isInstance(entity);
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean isNoAi(LivingEntity entity) {
        return entity instanceof Mob mob && mob.isNoAi();
    }

    public static void setNoAi(LivingEntity entity, boolean noAi) {
        if (entity instanceof Mob mob) mob.setNoAi(noAi);
    }

    public static boolean isSleeping(LivingEntity entity) {
        if (!isDinosaur(entity)) return false;
        try {
            return Boolean.TRUE.equals(entity.getClass().getMethod("isSleeping").invoke(entity));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean tranquilize(LivingEntity entity, int durationTicks) {
        if (!isDinosaur(entity)) return false;
        try {
            Method method = entity.getClass().getMethod("tranquilize", int.class);
            method.invoke(entity, Math.max(100, durationTicks));
            return true;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static String scanReport(LivingEntity entity) {
        if (!isDinosaur(entity)) return "No Jurassic Reborn dinosaur detected.";
        try {
            Object dinosaur = entity.getClass().getMethod("getDinosaur").invoke(entity);
            String species = invokeString(dinosaur, "getFormattedName", invokeString(dinosaur, "getName", "Unknown species"));
            String age = invokeString(entity, "getGrowthStage", "Unknown age class");
            String sleeping = String.valueOf(entity.getClass().getMethod("isSleeping").invoke(entity));
            String ageDays = String.valueOf(entity.getClass().getMethod("getDinosaurAge").invoke(entity));
            return "Species: " + species
                    + " | Growth: " + age
                    + " | Age: " + ageDays + " days"
                    + " | Sleeping: " + sleeping
                    + " | Health: " + Math.round(entity.getHealth()) + "/" + Math.round(entity.getMaxHealth());
        } catch (ReflectiveOperationException | LinkageError ex) {
            return "Jurassic Reborn entity detected; detailed scan data unavailable (API mismatch).";
        }
    }

    private static String invokeString(Object instance, String methodName, String fallback) {
        try {
            Object value = instance.getClass().getMethod(methodName).invoke(instance);
            return value == null ? fallback : String.valueOf(value);
        } catch (ReflectiveOperationException ex) {
            return fallback;
        }
    }
}
