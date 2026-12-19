package com.mantahcorp.technology.network;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server to client: the domes in the player's current dimension and their climate. Small, sent on
 * login, on dimension change and whenever a dome changes. The client does everything else (blend,
 * transitions) from this, so there are no per-tick packets.
 */
public record DomeSyncPayload(List<Entry> domes) implements CustomPacketPayload {
    public record Entry(UUID id, String name, int x, int y, int z, int radius, int height,
                        int preset, int weather, boolean active, boolean sky, boolean ready, int wind, int breaches) {}

    public static final Type<DomeSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MantahCorpTechnology.MOD_ID, "dome_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DomeSyncPayload> STREAM_CODEC =
            StreamCodec.of(DomeSyncPayload::write, DomeSyncPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, DomeSyncPayload payload) {
        buf.writeVarInt(payload.domes.size());
        for (Entry entry : payload.domes) {
            buf.writeUUID(entry.id());
            buf.writeUtf(entry.name(), 24);
            buf.writeInt(entry.x());
            buf.writeInt(entry.y());
            buf.writeInt(entry.z());
            buf.writeVarInt(entry.radius());
            buf.writeVarInt(entry.height());
            buf.writeVarInt(entry.preset());
            buf.writeVarInt(entry.weather());
            buf.writeBoolean(entry.active());
            buf.writeBoolean(entry.sky());
            buf.writeBoolean(entry.ready());
            buf.writeVarInt(entry.wind());
            buf.writeVarInt(entry.breaches());
        }
    }

    private static DomeSyncPayload read(RegistryFriendlyByteBuf buf) {
        int count = Math.min(16, buf.readVarInt());
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            entries.add(new Entry(buf.readUUID(), buf.readUtf(24), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));
        }
        return new DomeSyncPayload(entries);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
