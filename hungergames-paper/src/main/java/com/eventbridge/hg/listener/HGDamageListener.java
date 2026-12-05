package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.runtime.HGMatchRuntime;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;

public final class HGDamageListener implements Listener {

    private final HungerGamesPaper plugin;

    public HGDamageListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onMobTarget(EntityTargetLivingEntityEvent e) {
        if (!(e.getTarget() instanceof Player p)) return;

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        if (isHgPlayer(match, p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onMobDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        if (!isHgPlayer(match, p)) return;

        if (e.getDamager() instanceof Monster) {
            e.setCancelled(true);
            return;
        }

        if (e.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Monster) {
            e.setCancelled(true);
        }
    }

    private boolean isHgPlayer(HGMatchRuntime match, Player p) {
        return match.alivePlayers.contains(p.getUniqueId())
                || match.spectators.contains(p.getUniqueId())
                || match.participants.contains(p.getUniqueId());
    }
}
