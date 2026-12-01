package com.dragonempire.admin;

import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Private Admin Panel transport. This channel is used only by the companion
 * Fabric client; Bukkit remains authoritative for all admin operations.
 */
final class AdminPanelBridge implements PluginMessageListener {
    static final String CHANNEL = "desadmin:ui";
    private static final int PROTOCOL_VERSION = 1;

    private final AdminPanel plugin;
    private final Set<UUID> connectedClients = ConcurrentHashMap.newKeySet();

    AdminPanelBridge(AdminPanel plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
    }

    boolean open(Player player, Runnable inventoryFallback) {
        if (!connectedClients.contains(player.getUniqueId())) {
            inventoryFallback.run();
            return false;
        }
        sendTo(player, "OPEN\t" + PROTOCOL_VERSION);
        return true;
    }

    boolean isConnected(Player player) { return connectedClients.contains(player.getUniqueId()); }

    void forget(Player player) {
        connectedClients.remove(player.getUniqueId());
    }

    void shutdown() {
        connectedClients.clear();
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || message.length == 0 || message.length > 2048) return;
        String packet = new String(message, StandardCharsets.UTF_8).trim();
        if (packet.equals("HELLO\t" + PROTOCOL_VERSION)) {
            if (!player.hasPermission("dragonempire.admin")) return;
            connectedClients.add(player.getUniqueId());
            sendTo(player, "READY\t" + PROTOCOL_VERSION);
            plugin.getLogger().fine("Admin Panel client connected: " + player.getName());
            return;
        }
        if (packet.startsWith("PAGE\t") || packet.startsWith("ACTION\t")) {
            if (!player.hasPermission("dragonempire.admin")) {
                sendTo(player, "ERROR\tACCESS_DENIED");
                return;
            }
            plugin.handleClientPacket(player, packet);
        }
    }

    void sendTo(Player player, String packet) {
        player.sendPluginMessage(plugin, CHANNEL, packet.getBytes(StandardCharsets.UTF_8));
    }
}
