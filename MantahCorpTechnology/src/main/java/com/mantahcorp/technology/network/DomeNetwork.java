package com.mantahcorp.technology.network;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Sends the dome list to players when they join, change dimension, respawn, or when a dome changes. */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class DomeNetwork {
    private DomeNetwork() {}

    public static DomeSyncPayload build(ServerLevel level) {
        List<DomeSyncPayload.Entry> entries = new ArrayList<>();
        for (DomeSavedData.Record record : DomeSavedData.get(level).getDomes()) {
            entries.add(new DomeSyncPayload.Entry(record.id, record.name, record.x, record.y, record.z,
                    record.radius, record.height,
                    record.presetEnum().ordinal(), record.weatherEnum().ordinal(),
                    record.active, record.sky, DomeSavedData.STATUS_READY.equals(record.status), record.wind, record.breaches));
        }
        return new DomeSyncPayload(entries);
    }

    /** Tells every player in this dimension about the current domes. */
    public static void broadcast(ServerLevel level) {
        PacketDistributor.sendToPlayersInDimension(level, build(level));
    }

    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, build(player.serverLevel()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            send(player);
        }
    }
}
