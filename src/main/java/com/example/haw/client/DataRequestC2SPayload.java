package com.example.haw.client;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

public record DataRequestC2SPayload(String pointType) implements CustomPacketPayload {
    public static final Identifier DATA_REQUEST_PAYLOAD_ID = Identifier.fromNamespaceAndPath("haw", "data_request");
    public static final Type<DataRequestC2SPayload> ID = new CustomPacketPayload.Type<>(DATA_REQUEST_PAYLOAD_ID);

    public static final StreamCodec<FriendlyByteBuf, DataRequestC2SPayload> CODEC = StreamCodec.of(
            (buf, value) -> buf.writeUtf(value.pointType()),
            buf -> new DataRequestC2SPayload(buf.readUtf())
    );

    @Override
    public @NonNull Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}