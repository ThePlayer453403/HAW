package com.example.haw;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public record DataSendS2CPayload(String pointType, Map<String, TeleportPoint> data) implements CustomPacketPayload {
    public static final Identifier DATA_SEND_PAYLOAD_ID = Identifier.fromNamespaceAndPath("haw", "data_send");
    public static final Type<DataSendS2CPayload> ID = new CustomPacketPayload.Type<>(DATA_SEND_PAYLOAD_ID);

    public static final StreamCodec<FriendlyByteBuf, DataSendS2CPayload> CODEC =
            StreamCodec.of(
                    // ========== 写入方法 ==========
                    (buf, value) -> {
                        // 先写入 payloadType
                        buf.writeUtf(value.pointType() != null ? value.pointType() : "");

                        // 再写入 Map
                        Map<String, TeleportPoint> map = value.data();
                        buf.writeVarInt(map.size());  // 写入Map大小

                        map.forEach((key, point) -> {
                            // 写入键（String）
                            buf.writeUtf(key);

                            // 写入 TeleportPoint 所有字段
                            buf.writeUtf(point.name != null ? point.name : "");
                            buf.writeUtf(point.note != null ? point.note : "");
                            buf.writeUtf(point.world != null ? point.world : "");
                            buf.writeDouble(point.x);
                            buf.writeDouble(point.y);
                            buf.writeDouble(point.z);
                            buf.writeFloat(point.yaw);
                            buf.writeFloat(point.pitch);
                            buf.writeLong(point.createdAt);
                            buf.writeUtf(point.owner != null ? point.owner : "");
                        });
                    },

                    // ========== 读取方法 ==========
                    buf -> {
                        // 先读取 payloadType
                        String payloadType = buf.readUtf();

                        // 再读取 Map
                        int size = buf.readVarInt();  // 读取Map大小
                        Map<String, TeleportPoint> map = new HashMap<>(size);

                        for (int i = 0; i < size; i++) {
                            // 读取键
                            String key = buf.readUtf();

                            // 读取 TeleportPoint 所有字段
                            TeleportPoint point = new TeleportPoint();
                            point.name = buf.readUtf();
                            point.note = buf.readUtf();
                            point.world = buf.readUtf();
                            point.x = buf.readDouble();
                            point.y = buf.readDouble();
                            point.z = buf.readDouble();
                            point.yaw = buf.readFloat();
                            point.pitch = buf.readFloat();
                            point.createdAt = buf.readLong();
                            point.owner = buf.readUtf();

                            map.put(key, point);
                        }

                        return new DataSendS2CPayload(payloadType, map);  // 传入 payloadType 和 map
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}