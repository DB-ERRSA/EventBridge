package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import com.eventbridge.hg.runtime.HGMatchRuntime;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.UUID;

public final class HGDeathListener implements Listener {

    private final HungerGamesPaper plugin;

    public HGDeathListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        plugin.getLogger().info("[HG DEBUG] Death event fired for " + e.getEntity().getName());
        HGMatchRuntime match = plugin.activeMatch();

        plugin.getLogger().info("[HG DEBUG] activeMatch="
                + (match != null)
                + " active=" + (match != null && match.active)
                + " ended=" + (match != null && match.ended)
                + " aliveContains=" + (match != null && match.alivePlayers.contains(p.getUniqueId())));

        if (match == null || !match.active || match.ended) return;

        UUID uuid = p.getUniqueId();
        if (!match.alivePlayers.contains(uuid)) return;

        match.alivePlayers.remove(uuid);
        match.eliminatedPlayers.add(uuid);

        match.placementOrder.add(uuid);

        if (p.getKiller() != null) {
            UUID killerId = p.getKiller().getUniqueId();
            match.kills.put(killerId, match.kills.getOrDefault(killerId, 0) + 1);
        }

        plugin.refreshSpectatorVisibility();
        Bukkit.broadcastMessage("§c[HG] " + p.getName() + " has been eliminated!");
        plugin.sendRuntimeState("ACTIVE", 0, null);
        plugin.checkForWinner();

    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (!match.eliminatedPlayers.contains(p.getUniqueId())) return;

        HGArenaDefinitionPaper arena = plugin.currentArena();
        if (arena == null) return;

        Location spec = arena.spectatorSpawn;
        if (spec != null) {
            e.setRespawnLocation(spec);
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;

            plugin.makeSpectator(p, "§7[HG] You are now spectating.");

        }, 2L);
    }
}
