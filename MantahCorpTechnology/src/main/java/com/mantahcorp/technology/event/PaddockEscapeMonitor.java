package com.mantahcorp.technology.event;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.block.ModBlocks;
import com.mantahcorp.technology.data.PaddockSavedData;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Server-side, five-second perimeter checks. Alerts are action-bar popups, not incident reports. */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class PaddockEscapeMonitor {
    private static final int SCAN_INTERVAL_TICKS = 100;
    private static final double CAMERA_RANGE_HORIZONTAL = 32.0D;
    private static final double CAMERA_RANGE_VERTICAL = 18.0D;
    private static final Map<String, Long> ACTIVE_ALERTS = new HashMap<>();
    private static final Map<String, Integer> OUTSIDE_CONFIRMATIONS = new HashMap<>();
    private static final Map<String, Long> LAST_OUTSIDE_SCAN = new HashMap<>();

    private PaddockEscapeMonitor() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        long now = level.getGameTime();
        // We only need to schedule sensors twice per second. A ten-slot wheel
        // still gives every camera one scan per five seconds without rebuilding
        // the saved camera list on every single game tick.
        if (now % 10L != 0L) return;

        PaddockSavedData data = PaddockSavedData.get(level);
        long scanCycle = Math.floorDiv(now, SCAN_INTERVAL_TICKS);
        long scanSlot = Math.floorDiv(now, 10L);
        if (now % SCAN_INTERVAL_TICKS == 0) {
            pruneOldEntries(ACTIVE_ALERTS, now);
            pruneOldEntries(LAST_OUTSIDE_SCAN, scanCycle * SCAN_INTERVAL_TICKS);
            OUTSIDE_CONFIRMATIONS.keySet().removeIf(key -> !LAST_OUTSIDE_SCAN.containsKey(key));
        }

        for (BlockPos cameraPos : data.getCameras()) {
            // Hash each camera into one of ten half-second slots. A camera
            // still scans every five seconds, but queries are spread out.
            if (Math.floorMod(scanSlot, 10L)
                    != Math.floorMod(cameraPos.asLong(), 10L)) continue;
            if (!level.hasChunkAt(cameraPos)) continue;
            if (!level.getBlockState(cameraPos).is(ModBlocks.SECURITY_CAMERA.get())) {
                data.unregisterCamera(cameraPos);
                continue;
            }

            PaddockSavedData.Paddock paddock = data.findPaddockForCamera(cameraPos);
            if (paddock == null) continue;

            AABB sensor = new AABB(cameraPos).inflate(
                    CAMERA_RANGE_HORIZONTAL, CAMERA_RANGE_VERTICAL, CAMERA_RANGE_HORIZONTAL);
            for (LivingEntity dinosaur : level.getEntitiesOfClass(LivingEntity.class, sensor,
                    entity -> entity.isAlive() && JurassicRebornBridge.isDinosaur(entity))) {
                String alertKey = level.dimension().location() + "|" + paddock.name().toLowerCase(java.util.Locale.ROOT) + "|" + dinosaur.getUUID();
                if (paddock.contains(dinosaur.blockPosition())) {
                    ACTIVE_ALERTS.remove(alertKey);
                    OUTSIDE_CONFIRMATIONS.remove(alertKey);
                    LAST_OUTSIDE_SCAN.remove(alertKey);
                    continue;
                }

                // Count at most once per five-second scan, even if several cameras see the same dinosaur.
                if (LAST_OUTSIDE_SCAN.getOrDefault(alertKey, Long.MIN_VALUE) != scanCycle) {
                    OUTSIDE_CONFIRMATIONS.merge(alertKey, 1, Integer::sum);
                    LAST_OUTSIDE_SCAN.put(alertKey, scanCycle);
                }

                if (OUTSIDE_CONFIRMATIONS.getOrDefault(alertKey, 0) >= 2
                        && !ACTIVE_ALERTS.containsKey(alertKey)) {
                    ACTIVE_ALERTS.put(alertKey, now);
                    String species = dinosaur.hasCustomName()
                            ? dinosaur.getCustomName().getString()
                            : dinosaur.getType().getDescription().getString();
                    Component alert = Component.literal("⚠ DINOSAUR ESCAPED  //  " + species
                            + "  //  PADDOCK: " + paddock.name()
                            + "  //  CAMERA: " + cameraPos.toShortString());
                    for (var player : level.players()) {
                        player.displayClientMessage(alert, true);
                    }
                }
            }
        }
    }

    private static void pruneOldEntries(Map<String, Long> entries, long now) {
        Iterator<Map.Entry<String, Long>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().getValue() > 12_000L) iterator.remove();
        }
    }
}
