package com.mantahcorp.technology.data;

import com.mantahcorp.technology.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashMap;
import java.util.Map;

public final class ConsoleLinks extends SavedData {
    private final Map<BlockPos,BlockPos> links = new HashMap<>();

    public static ConsoleLinks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(ConsoleLinks::new, ConsoleLinks::load, null),
                "mantahcorp_console_links");
    }

    public void connect(BlockPos keyboard, BlockPos monitor) {
        links.put(keyboard.immutable(), monitor.immutable());
        setDirty();
    }

    public void remove(BlockPos pos) {
        if (links.entrySet().removeIf(e -> e.getKey().equals(pos) || e.getValue().equals(pos))) setDirty();
    }

    public BlockPos monitor(BlockPos keyboard) { return links.get(keyboard); }

    public boolean valid(ServerLevel level, BlockPos pos, Player player) {
        BlockPos monitor = links.get(pos);
        if (!player.isSpectator() && player.distanceToSqr(pos.getCenter()) <= 64 && monitor != null
                && pos.distSqr(monitor) <= 256 && level.hasChunkAt(monitor)
                && level.getBlockState(pos).is(ModBlocks.KEYBOARD.get())
                && level.getBlockState(monitor).is(ModBlocks.MONITOR.get())) {
            if (com.mantahcorp.technology.block.MonitorWall.find(level,monitor) != null) return true;
            player.sendSystemMessage(Component.literal("Complete a rectangular screen up to 10 × 10, facing one direction."));
            return false;
        }
        player.sendSystemMessage(Component.literal("Use the link tool on a monitor, then on a keyboard within 16 blocks."));
        return false;
    }

    public static ConsoleLinks load(CompoundTag tag, HolderLookup.Provider provider) {
        ConsoleLinks result = new ConsoleLinks();
        for (Tag t : tag.getList("Links", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag)t;
            result.links.put(BlockPos.of(entry.getLong("Keyboard")), BlockPos.of(entry.getLong("Monitor")));
        }
        return result;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        links.forEach((keyboard, monitor) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Keyboard", keyboard.asLong());
            entry.putLong("Monitor", monitor.asLong());
            list.add(entry);
        });
        tag.put("Links", list);
        return tag;
    }
}
