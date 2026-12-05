package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.runtime.HGMatchRuntime;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class HGWorldListener implements Listener {

    private final HungerGamesPaper plugin;

    public HGWorldListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onMobSpawn(CreatureSpawnEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (e.getEntity() instanceof Monster) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onMobDamage(EntityDamageByEntityEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (!(e.getEntity() instanceof Player)) return;

        if (e.getDamager() instanceof Monster) {
            e.setCancelled(true);
        }
    }
}