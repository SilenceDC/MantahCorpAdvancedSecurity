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
    private static volatile Class<?> dinosaurEntityClass;
    private static volatile boolean dinosaurClassResolved;

    /** Method name pairs {current, maximum} tried, in order, to read a stamina or energy value. */
    private static final String[][] STAMINA_METHODS = {
            {"getStamina", "getMaxStamina"},
            {"getEnergy", "getMaxEnergy"}
    };

    private JurassicRebornBridge() {}

    public static boolean isDinosaur(Entity entity) {
        if (entity == null) return false;
        Class<?> dinosaurClass = dinosaurEntityClass;
        if (!dinosaurClassResolved) {
            synchronized (JurassicRebornBridge.class) {
                if (!dinosaurClassResolved) {
                    try {
                        dinosaurEntityClass = Class.forName(DINO_CLASS, false, entity.getClass().getClassLoader());
                    } catch (ClassNotFoundException | LinkageError ignored) {
                        dinosaurEntityClass = null;
                    }
                    dinosaurClassResolved = true;
                }
                dinosaurClass = dinosaurEntityClass;
            }
        }
        return dinosaurClass != null && dinosaurClass.isInstance(entity);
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

    /** Species name from Jurassic Reborn, or null if it is not available. */
    public static String speciesName(LivingEntity entity) {
        if (!isDinosaur(entity)) return null;
        try {
            Object dinosaur = entity.getClass().getMethod("getDinosaur").invoke(entity);
            String name = invokeString(dinosaur, "getFormattedName", null);
            return name != null ? name : invokeString(dinosaur, "getName", null);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    /**
     * Stamina or energy as {current, maximum}, only if the Jurassic Reborn entity really exposes it.
     * Returns null otherwise; callers must then say it is not available and never make up a value.
     */
    public static double[] stamina(LivingEntity entity) {
        if (!isDinosaur(entity)) return null;
        for (String[] pair : STAMINA_METHODS) {
            try {
                Object value = entity.getClass().getMethod(pair[0]).invoke(entity);
                Object max = entity.getClass().getMethod(pair[1]).invoke(entity);
                if (value instanceof Number current && max instanceof Number maximum && maximum.doubleValue() > 0.0) {
                    return new double[] {current.doubleValue(), maximum.doubleValue()};
                }
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // try the next candidate
            }
        }
        return null;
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
