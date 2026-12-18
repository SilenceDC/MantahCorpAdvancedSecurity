package com.mantahcorp.technology.dome;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.item.TrackingTagItem;
import com.mantahcorp.technology.network.DomeNetwork;
import com.mantahcorp.technology.util.JurassicRebornBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Polls loaded collars in the Overworld. Chunk unloads and deaths are never breaches. */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class DomeSecurity {
    private static Map<UUID, UUID> lastInside = Map.of();

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) return;
        ServerLevel level = event.getServer().overworld();
        var data = DomeSavedData.get(level);
        var ready = data.getDomes().stream().filter(d -> DomeSavedData.STATUS_READY.equals(d.status)).toList();
        if (ready.isEmpty()) {
            lastInside = Map.of();
            return;
        }
        Map<UUID, UUID> inside = new HashMap<>();
        boolean changed = false;
        for (var entity : level.getAllEntities()) {
            if (!(entity instanceof LivingEntity animal) || !animal.isAlive() || animal.getCustomName() == null) continue;
            String name = animal.getCustomName().getString();
            if (!name.startsWith(TrackingTagItem.MARKER + "|") || !JurassicRebornBridge.isDinosaur(animal)) continue;
            UUID id = animal.getUUID();
            var previous = data.find(lastInside.get(id));
            if (previous != null && ready.contains(previous)) {
                if (contains(previous, animal, 1.5)) {
                    inside.put(id, previous.id);
                    continue;
                }
                previous.breaches = Math.min(previous.breaches, Integer.MAX_VALUE - 1) + 1;
                changed = true;
                var message = Component.literal("[MC CONTAINMENT] " + TrackingTagItem.displayName(name)
                        + " left " + previous.name + " near " + animal.blockPosition().toShortString());
                for (var player : level.players()) {
                    if (player.hasPermissions(2) || player.getUUID().equals(previous.owner)) player.sendSystemMessage(message);
                }
            }
            for (var dome : ready) {
                if (contains(dome, animal, 0)) {
                    inside.put(id, dome.id);
                    break;
                }
            }
        }
        lastInside = inside;
        if (changed) {
            data.touch();
            DomeNetwork.broadcast(level);
        }
    }

    private static boolean contains(DomeSavedData.Record dome, LivingEntity animal, double margin) {
        double dy = animal.getY() - dome.y;
        double dx = (animal.getX() - dome.x - .5) / (dome.radius - 1 + margin);
        double dz = (animal.getZ() - dome.z - .5) / (dome.radius - 1 + margin);
        double h = dy / (dome.height - 1 + margin);
        return dy >= -margin && dx * dx + dz * dz + h * h < 1;
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { lastInside = Map.of(); }
}
