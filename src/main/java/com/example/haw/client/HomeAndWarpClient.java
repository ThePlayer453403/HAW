package com.example.haw.client;

import com.example.haw.DataSendS2CPayload;
import com.example.haw.TeleportPoint;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;

import java.util.Map;

public class HomeAndWarpClient implements ClientModInitializer {
    public static Map<String, TeleportPoint> warp;
    public static Map<String, TeleportPoint> home;
    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register(HomeAndWarpClient::registerChatCommand);
        ClientPlayNetworking.registerGlobalReceiver(DataSendS2CPayload.ID, ((payload, context) -> {
            Map<String, TeleportPoint> data = payload.data();

            if (payload.pointType().contains("warp")) {
                warp = payload.data();
            } else if (payload.pointType().contains("home")) {
                home = payload.data();
            }

            if (payload.pointType().contains("output")) {
                data.forEach((key, point) -> {
                    sendMessage("Received teleport point: " + key);
                    sendMessage("  Name: " + point.name);
                    sendMessage("  Note: " + point.note);
                    sendMessage("  World: " + point.world);
                    sendMessage("  Position: (" + point.x + ", " + point.y + ", " + point.z + ")");
                    sendMessage("  Rotation: (" + point.yaw + ", " + point.pitch + ")");
                    sendMessage("  Created: " + new java.util.Date(point.createdAt));
                    sendMessage("  Owner: " + point.owner);
                });
            }
        }));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            DataRequestC2SPayload payloadWarp = new DataRequestC2SPayload("warp");
            DataRequestC2SPayload payloadHome = new DataRequestC2SPayload("home");
            ClientPlayNetworking.send(payloadWarp);
            ClientPlayNetworking.send(payloadHome);
        });
    }

    public static void sendMessage(String message) {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.sendOverlayMessage(Component.literal(message));
        }
    }

    public static void registerChatCommand(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext ignoredRegistryAccess) {
        dispatcher.register(ClientCommands.literal("haw-client")
                .then(ClientCommands.literal("warp").executes((context -> {
                    DataRequestC2SPayload payload = new DataRequestC2SPayload("warp output");
                    ClientPlayNetworking.send(payload);
                    return 1;
                })))
                .then(ClientCommands.literal("home").executes(context -> {
                    DataRequestC2SPayload payload = new DataRequestC2SPayload("home output");
                    ClientPlayNetworking.send(payload);
                    return 1;
                }))
        );
    }

}
