package com.mantahcorp.technology.dome.build;

import com.mantahcorp.technology.MantahCorpTechnology;
import com.mantahcorp.technology.dome.DomeSavedData;
import com.mantahcorp.technology.network.DomeNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Runs the single active dome job. Idle cost is one null check per server tick. Jobs are not
 * persisted: if the server stops mid-build the dome record stays BUILDING and the owner resumes it.
 */
@EventBusSubscriber(modid = MantahCorpTechnology.MOD_ID)
public final class DomeManager {
    private static DomeBuildJob job;

    private DomeManager() {}

    public static DomeBuildJob job() {
        return job;
    }

    public static boolean start(DomeBuildJob newJob) {
        if (job != null) {
            return false;
        }
        job = newJob;
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        DomeBuildJob current = job;
        if (current == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (current.tick(server)) {
            finish(server, current);
            job = null;
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        job = null;
    }

    private static void finish(MinecraftServer server, DomeBuildJob finished) {
        ServerLevel level = server.getLevel(finished.dimension());
        String message;
        if (level != null) {
            DomeSavedData data = DomeSavedData.get(level);
            DomeSavedData.Record record = data.find(finished.domeId());
            if (finished.mode() == DomeBuildJob.Mode.REMOVE) {
                if (record != null) {
                    data.remove(record.id);
                }
                message = "Dome removed: " + finished.placed() + " dome blocks erased.";
            } else {
                if (record != null) {
                    record.status = DomeSavedData.STATUS_READY;
                    record.placed += finished.placed();
                    record.existing = finished.existing();
                    record.skipped = finished.skipped();
                    data.touch();
                }
                message = "Dome shell finished: " + finished.placed() + " blocks placed, "
                        + finished.existing() + " already there, " + finished.treesRemoved() + " trees removed ("
                        + finished.treeBlocksRemoved() + " blocks), " + finished.skipped()
                        + " positions blocked by terrain or other blocks (these are gaps in the shell). "
                        + "The dome's climate is now active; use the MC Command Tablet (DOME CLIMATE) to change it.";
            }
            DomeNetwork.broadcast(level);
        } else {
            message = "Dome job finished.";
        }
        ServerPlayer player = server.getPlayerList().getPlayer(finished.owner());
        if (player != null) {
            player.sendSystemMessage(Component.literal("[Dome] " + message));
        }
    }
}
