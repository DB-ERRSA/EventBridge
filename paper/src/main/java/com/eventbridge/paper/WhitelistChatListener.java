package com.eventbridge.paper;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.entity.Player;

public final class WhitelistChatListener implements Listener {
    private final EventBridgePaper plugin;
    public WhitelistChatListener(EventBridgePaper plugin) { this.plugin = plugin; }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        String scope = plugin.getPendingWhitelistAddScope(p);
        if (scope == null) return;

        e.setCancelled(true);
        String msg = e.getMessage().trim();
        if (msg.equalsIgnoreCase("cancel")) {
            plugin.cancelWhitelistAdd(p);
            p.sendMessage("§7Whitelist add cancelled.");
            return;
        }

        plugin.cancelWhitelistAdd(p);
        String[] parts = scope.split("\u0000", 2);
        String server = parts[0];
        String destinationId = parts.length > 1 && !parts[1].isBlank() ? parts[1] : null;
        plugin.sendWhitelistModify(p, server, destinationId, msg, true);
        p.sendMessage("§7Sent whitelist add for §f" + msg + " §7on §b" + server
                + (destinationId == null ? "" : "§7/§b" + destinationId));

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.openWhitelistMenuLoading(p, server, destinationId);
            plugin.sendAdminWhitelistList(p, server, destinationId);
        });
    }
}
