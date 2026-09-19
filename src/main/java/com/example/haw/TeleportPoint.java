package com.example.haw;

import com.google.gson.annotations.SerializedName;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class TeleportPoint {
    public String name;
    @SerializedName(value = "note", alternate = {"comment"})
    public String note;
    @SerializedName(value = "world", alternate = {"dimensionId"})
    public String world;
    public double x;
    public double y;
    public double z;
    public float yaw;
    public float pitch;
    @SerializedName(value = "createdAt", alternate = {"timestamp"})
    public long createdAt;
    public String owner;

    public TeleportPoint() {
    }

    public TeleportPoint(String name, String note, ServerPlayer player, String owner, ServerLevel world) {
        this.name = name;
        this.note = note == null ? "" : note;
        this.world = world.dimension().registryKey().toString();
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
        this.yaw = player.getYRot(1.0F);
        this.pitch = player.getXRot(1.0F);
        this.createdAt = System.currentTimeMillis();
        this.owner = owner;
    }
}
