package com.dragonempire.admin.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class DESAdminClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.clientboundPlay().register(AdminPayload.TYPE, AdminPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AdminPayload.TYPE, AdminPayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(AdminPayload.TYPE, (payload, context) -> {
            String packet = new String(payload.data(), StandardCharsets.UTF_8).trim();
            context.client().execute(() -> handlePacket(packet));
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (ClientPlayNetworking.canSend(AdminPayload.TYPE)) {
                send("HELLO\\t1");
            } else if (client.player != null) {
                client.player.sendSystemMessage(Component.literal("[DES Admin] This server has not advertised the Admin Panel channel."));
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> {
                    if (client.gui.screen() instanceof AdminPanelScreen) client.gui.setScreen(null);
                })
        );
    }

    static void send(String packet) {
        if (ClientPlayNetworking.canSend(AdminPayload.TYPE)) {
            ClientPlayNetworking.send(new AdminPayload(packet.getBytes(StandardCharsets.UTF_8)));
        }
    }

    static void requestPage(String page) {
        send("PAGE\\t" + page);
    }

    static void runAction(String action, String... args) {
        StringBuilder packet = new StringBuilder("ACTION\\t").append(action);
        for (String arg : args) packet.append('\\t').append(arg);
        send(packet.toString());
    }

    private void handlePacket(String packet) {
        Minecraft client = Minecraft.getInstance();
        if ("READY\\t1".equals(packet)) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("[DES Admin] Secure panel connection established."));
        } else if ("OPEN\\t1".equals(packet)) {
            client.gui.setScreen(new AdminPanelScreen());
        } else if (packet.startsWith("DATA\\t")) {
            String[] fields = packet.split("\\t", 3);
            if (fields.length == 3 && client.gui.screen() instanceof AdminPanelScreen) {
                try {
                    String rows = new String(Base64.getDecoder().decode(fields[2]), StandardCharsets.UTF_8);
                    client.gui.setScreen(new AdminPanelScreen(fields[1], rows));
                } catch (IllegalArgumentException ex) {
                    if (client.player != null) client.player.sendSystemMessage(Component.literal("[DES Admin] Invalid server response."));
                }
            }
        } else if (packet.startsWith("REFRESH\\t")) {
            String page = packet.substring(8);
            if (client.gui.screen() instanceof AdminPanelScreen) requestPage(page);
        } else if (packet.startsWith("NOTICE\\t")) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("[DES Admin] " + packet.substring(7)));
        } else if (packet.startsWith("ERROR\\t")) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("[DES Admin] " + packet.substring(6)));
        }
    }
}
