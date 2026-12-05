package com.eventbridge.spleef.listener;

import com.eventbridge.spleef.SpleefPaper;
import com.eventbridge.spleef.runtime.SpleefMatchRuntime;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

public final class SpleefPvpListener implements Listener {

    private final SpleefPaper plugin;

    public SpleefPvpListener(SpleefPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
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
    }
}