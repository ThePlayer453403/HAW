package com.example.haw.client;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;


public record DataRequestC2SPayload(String type) implements CustomPayload {
    public static final Identifier DATA_REQUEST_PAYLOAD_ID = Identifier.of("haw", "data_request");
    public static final Id<DataRequestC2SPayload> ID = new CustomPayload.Id<>(DATA_REQUEST_PAYLOAD_ID);
    public static final PacketCodec<PacketByteBuf, DataRequestC2SPayload> CODEC = PacketCodec.of((value, buf) -> buf.writeString(value.type), buf -> new DataRequestC2SPayload(buf.readString()));
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
