package com.mantahcorp.technology.network;

import com.mantahcorp.technology.MantahCorpTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenStation(BlockPos pos, boolean keyboard, BlockPos panel) implements CustomPacketPayload {
    public static final Type<OpenStation> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            MantahCorpTechnology.MOD_ID, "open_station"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenStation> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenStation::pos, ByteBufCodecs.BOOL, OpenStation::keyboard,
            BlockPos.STREAM_CODEC, OpenStation::panel, OpenStation::new);
    @Override public Type<OpenStation> type() { return TYPE; }
}
