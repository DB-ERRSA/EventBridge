package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.runtime.HGMatchRuntime;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class HGPvpListener implements Listener {

    private final HungerGamesPaper plugin;

    public HGPvpListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        if (!(e.getEntity() instanceof Player victim)) return;
        if (!(e.getDamager() instanceof Player attacker)) return;

        if (!match.alivePlayers.contains(victim.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        if (!match.alivePlayers.contains(attacker.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        if (match.gracePeriod) {
            e.setCancelled(true);
            attacker.sendMessage("§e[HG] PvP is disabled during grace period.");
        }
    }
}