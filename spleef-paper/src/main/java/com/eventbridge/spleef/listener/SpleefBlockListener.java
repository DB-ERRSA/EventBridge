package com.eventbridge.spleef.listener;

import com.eventbridge.spleef.SpleefPaper;
import com.eventbridge.spleef.runtime.SpleefMatchRuntime;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

public final class SpleefBlockListener implements Listener {

    private final SpleefPaper plugin;

    public SpleefBlockListener(SpleefPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        Player p = e.getPlayer();

        if (!match.active || !match.alivePlayers.contains(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        Block block = e.getBlock();
        Material type = block.getType();

        if (type != Material.SNOW_BLOCK && type != Material.SNOW) {
            e.setCancelled(true);
            return;
        }

        match.rememberBrokenBlock(block.getLocation(), block.getBlockData());

        e.setDropItems(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        // No building during Spleef.
        e.setCancelled(true);
    }

    @EventHandler
    public void onSnowballHit(EntityDamageByEntityEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        if (!(e.getDamager() instanceof Snowball snowball)) return;
        if (!(e.getEntity() instanceof Player victim)) return;
        if (!(snowball.getShooter() instanceof Player shooter)) return;

        if (!match.alivePlayers.contains(victim.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        if (!match.alivePlayers.contains(shooter.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        // Snowballs normally do no damage. Give them real knockback/damage behavior.
        e.setDamage(1.0);
    }



    @EventHandler
    public void onFallDamage(EntityDamageEvent e) {
        SpleefMatchRuntime match = plugin.activeMatch();
        if (match == null || match.ended) return;

        if (!(e.getEntity() instanceof Player p)) return;

        if (!match.participants.contains(p.getUniqueId())) return;

        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) {
            e.setCancelled(true);
        }
    }
}