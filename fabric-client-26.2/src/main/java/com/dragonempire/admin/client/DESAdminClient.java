package com.dragonempire.admin.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;

public final class DESAdminClient implements ClientModInitializer {
    private static final String CHANNEL = "desadmin:ui";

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
                ClientPlayNetworking.send(new AdminPayload(
                        ("HELLO\t1").getBytes(StandardCharsets.UTF_8)
                ));
            } else {
                client.player.displayClientMessage(
                        Component.literal("[DES Admin] This server has not advertised the Admin Panel channel."),
                        false
                );
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> {
                    if (client.gui.screen() instanceof AdminPanelScreen) {
                        client.gui.setScreen(null);
                    }
                })
        );
    }

    private void handlePacket(String packet) {
        Minecraft client = Minecraft.getInstance();
        if ("READY\t1".equals(packet)) {
            if (client.player != null) {
                client.player.displayClientMessage(
                        Component.literal("[DES Admin] Secure panel connection established."),
                        false
                );
            }
        } else if ("OPEN\t1".equals(packet)) {
            client.gui.setScreen(new AdminPanelScreen());
        } else if (packet.startsWith("ERROR\t")) {
            if (client.player != null) {
                client.player.displayClientMessage(
                        Component.literal("[DES Admin] " + packet.substring(6)),
                        false
                );
            }
        }
    }
}
