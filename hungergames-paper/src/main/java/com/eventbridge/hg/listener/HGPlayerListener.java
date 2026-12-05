package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.GameMode;
import org.bukkit.event.player.PlayerJoinEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class HGPlayerListener implements Listener {

    private final HungerGamesPaper plugin;
    private final Set<UUID> frozen = new HashSet<>();

    public HGPlayerListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    // Called by HungerGamesPaper when match starts
    public void freeze(Player p) {
        frozen.add(p.getUniqueId());
    }

    public void unfreeze(Player p) {
        frozen.remove(p.getUniqueId());
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (e.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!frozen.contains(e.getPlayer().getUniqueId())) return;
        if (e.getTo() == null) return;

        boolean moved =
                e.getFrom().getX() != e.getTo().getX()
                        || e.getFrom().getY() != e.getTo().getY()
                        || e.getFrom().getZ() != e.getTo().getZ();

        if (moved) {
            e.setTo(e.getFrom());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.handleRuntimeJoin(e.getPlayer());
    }
}