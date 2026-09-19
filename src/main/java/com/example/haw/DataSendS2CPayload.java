package com.example.haw;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

public record DataSendS2CPayload(String type, Map<String, TeleportPoint> data) implements CustomPayload {
    public static final Identifier DATA_SEND_PAYLOAD_ID = Identifier.of("haw", "data_send");
    public static final CustomPayload.Id<DataSendS2CPayload> ID = new CustomPayload.Id<>(DATA_SEND_PAYLOAD_ID);

    public static final PacketCodec<PacketByteBuf, DataSendS2CPayload> CODEC =
            PacketCodec.of(
                    // ========== 写入方法 ==========
                    (value, buf) -> {
                        // 先写入 type
                        buf.writeString(value.type() != null ? value.type() : "");

                        // 再写入 Map
                        Map<String, TeleportPoint> map = value.data();
                        buf.writeVarInt(map.size());  // 写入Map大小

                        map.forEach((key, point) -> {
                            // 写入键（String）
                            buf.writeString(key);

                            // 写入 TeleportPoint 所有字段
                            buf.writeString(point.name != null ? point.name : "");
                            buf.writeString(point.note != null ? point.note : "");
                            buf.writeString(point.world != null ? point.world : "");
                            buf.writeDouble(point.x);
                            buf.writeDouble(point.y);
                            buf.writeDouble(point.z);
                            buf.writeFloat(point.yaw);
                            buf.writeFloat(point.pitch);
                            buf.writeLong(point.createdAt);
                            buf.writeString(point.owner != null ? point.owner : "");
                        });
                    },

                    // ========== 读取方法 ==========
                    buf -> {
                        // 先读取 type
                        String type = buf.readString();

                        // 再读取 Map
                        int size = buf.readVarInt();  // 读取Map大小
                        Map<String, TeleportPoint> map = new HashMap<>(size);

                        for (int i = 0; i < size; i++) {
                            // 读取键
                            String key = buf.readString();

                            // 读取 TeleportPoint 所有字段
                            TeleportPoint point = new TeleportPoint();
                            point.name = buf.readString();
                            point.note = buf.readString();
                            point.world = buf.readString();
                            point.x = buf.readDouble();
                            point.y = buf.readDouble();
                            point.z = buf.readDouble();
                            point.yaw = buf.readFloat();
                            point.pitch = buf.readFloat();
                            point.createdAt = buf.readLong();
                            point.owner = buf.readString();

                            map.put(key, point);
                        }

                        return new DataSendS2CPayload(type, map);  // 传入 type 和 map
                    }
            );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}