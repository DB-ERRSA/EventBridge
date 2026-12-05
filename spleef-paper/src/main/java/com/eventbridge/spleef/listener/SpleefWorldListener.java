package com.eventbridge.spleef.listener;

import com.eventbridge.spleef.SpleefPaper;
import com.eventbridge.spleef.runtime.SpleefMatchRuntime;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class SpleefWorldListener implements Listener {

    private final SpleefPaper plugin;

    public SpleefWorldListener(SpleefPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onMobSpawn(CreatureSpawnEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (e.getEntity() instanceof Monster) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onMobDamage(EntityDamageByEntityEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (!(e.getEntity() instanceof Player)) return;

        if (e.getDamager() instanceof Monster) {
            e.setCancelled(true);
        }
    }
}