package com.eventbridge.hg.listener;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.runtime.HGMatchRuntime;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.event.player.PlayerQuitEvent;

public final class HGSpectatorListener implements Listener {

    private final HungerGamesPaper plugin;

    public HGSpectatorListener(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    public static ItemStack spectatorCompass() {
        ItemStack item = new ItemStack(Material.COMPASS);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName("§bSpectator Compass");
            meta.setLore(List.of("§7Right-click to cycle alive players."));
            item.setItemMeta(meta);
        }

        return item;
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }



    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onCompassUse(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        HGMatchRuntime match = plugin.activeMatch();

        if (match == null) return;
        if (!match.spectators.contains(p.getUniqueId())) return;
        if (e.getItem() == null || e.getItem().getType() != Material.COMPASS) return;

        e.setCancelled(true);

        List<UUID> alive = new ArrayList<>(match.alivePlayers);
        if (alive.isEmpty()) {
            p.sendMessage("§7[HG] No alive players to spectate.");
            return;
        }

        UUID currentTarget = null;

        if (p.getSpectatorTarget() instanceof Player target) {
            currentTarget = target.getUniqueId();
        }

        int nextIndex = 0;

        if (currentTarget != null) {
            int currentIndex = alive.indexOf(currentTarget);
            if (currentIndex >= 0) {
                nextIndex = (currentIndex + 1) % alive.size();
            }
        }

        for (int i = 0; i < alive.size(); i++) {
            int index = (nextIndex + i) % alive.size();

            Player target = Bukkit.getPlayer(alive.get(index));

            if (target != null && target.isOnline()) {
                p.setSpectatorTarget(target);
                p.sendMessage("§b[HG] Now spectating §f" + target.getName());
                return;
            }
        }

        p.sendMessage("§7[HG] No alive players available.");
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;

        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        if (match.spectators.contains(p.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        HGMatchRuntime match = plugin.activeMatch();
        if (match == null) return;

        UUID id = e.getPlayer().getUniqueId();

        match.alivePlayers.remove(id);
        match.spectators.remove(id);
    }
}