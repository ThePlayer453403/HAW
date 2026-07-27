package com.example.haw.client;

import com.example.haw.DataSendS2CPayload;
import com.example.haw.TeleportPoint;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.text.Text;

import java.util.Map;

public class HomeAndWarpClient implements ClientModInitializer {
    public static Map<String, TeleportPoint> warp;
    public static Map<String, TeleportPoint> home;
    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register(HomeAndWarpClient::registerChatCommand);
        ClientPlayNetworking.registerGlobalReceiver(DataSendS2CPayload.ID, ((payload, context) -> {
            Map<String, TeleportPoint> data = payload.data();

            if (payload.type().contains("warp")) {
                warp = payload.data();
            } else if (payload.type().contains("home")) {
                home = payload.data();
            }
            
            if (payload.type().contains("output")) {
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
            DataRequestC2SPayload payloadWarp = new DataRequestC2SPayload("warp output");
            DataRequestC2SPayload payloadHome = new DataRequestC2SPayload("home output");
            ClientPlayNetworking.send(payloadWarp);
            ClientPlayNetworking.send(payloadHome);
        });
    }
    
    public static void sendMessage(String message) {
        if (MinecraftClient.getInstance().player != null) {
            MinecraftClient.getInstance().player.sendMessage(Text.literal(message), false);
        }
    }

    public static void registerChatCommand(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess ignoredRegistryAccess) {
        dispatcher.register(ClientCommandManager.literal("haw-client")
                .then(ClientCommandManager.literal("warp").executes((context -> {
                    DataRequestC2SPayload payload = new DataRequestC2SPayload("warp output");
                    ClientPlayNetworking.send(payload);
                    return 1;
                })))
                .then(ClientCommandManager.literal("home").executes(context -> {
                    DataRequestC2SPayload payload = new DataRequestC2SPayload("home output");
                    ClientPlayNetworking.send(payload);
                    return 1;
                }))
        );
    }

}
