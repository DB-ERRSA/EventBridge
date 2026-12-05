package com.eventbridge.paper;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class EventServerListener implements Listener {

    private final JavaPlugin plugin;

    public EventServerListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!plugin.getConfig().getBoolean("event-server.enabled")) return;

        Player p = e.getPlayer();

        String worldName = plugin.getConfig().getString("event-server.force-world");
        World world = Bukkit.getWorld(worldName);

        if (world == null) {
            plugin.getLogger().warning("Event world not found: " + worldName);
            return;
        }

        Location spawn = new Location(
                world,
                plugin.getConfig().getDouble("event-server.spawn.x"),
                plugin.getConfig().getDouble("event-server.spawn.y"),
                plugin.getConfig().getDouble("event-server.spawn.z"),
                (float) plugin.getConfig().getDouble("event-server.spawn.yaw"),
                (float) plugin.getConfig().getDouble("event-server.spawn.pitch")
        );

        Bukkit.getScheduler().runTask(plugin, () -> p.teleport(spawn));
    }
}
