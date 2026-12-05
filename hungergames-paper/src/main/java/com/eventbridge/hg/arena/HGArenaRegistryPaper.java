package com.eventbridge.hg.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.WorldCreator;

public final class HGArenaRegistryPaper {
    private final Map<String, HGArenaDefinitionPaper> arenas = new HashMap<>();

    public HGArenaDefinitionPaper get(String id) {
        if (id == null) return null;
        return arenas.get(id.toLowerCase());
    }

    public void load(File file) {
        Bukkit.getLogger().info("[HG DEBUG] USING UPDATED LOAD METHOD");
        Bukkit.getLogger().info("[HG DEBUG] Loading file: " + file.getAbsolutePath());
        arenas.clear();

        if (file == null || !file.exists()) {
            return;
        }

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("arenas");
        if (root == null) {
            return;
        }

        for (String arenaId : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(arenaId);
            if (sec == null) continue;

            HGArenaDefinitionPaper arena = new HGArenaDefinitionPaper();
            arena.id = arenaId;
            arena.displayName = sec.getString("displayName", arenaId);
            arena.worldName = sec.getString("world");
            arena.minPlayers = sec.getInt("minPlayers", 2);
            arena.maxPlayers = sec.getInt("maxPlayers", 24);

            arena.lobbySpawn = readLocation(sec.getConfigurationSection("lobby"), arena.worldName);
            arena.spectatorSpawn = readLocation(sec.getConfigurationSection("spectator"), arena.worldName);
            arena.deathmatchCenter = readLocation(sec.getConfigurationSection("deathmatch"), arena.worldName);

            arena.boundsPos1 = readLocation(sec.getConfigurationSection("bounds.pos1"), arena.worldName);
            arena.boundsPos2 = readLocation(sec.getConfigurationSection("bounds.pos2"), arena.worldName);

            ConfigurationSection spawnsSec = sec.getConfigurationSection("spawns");

            if (spawnsSec == null) {
                Bukkit.getLogger().warning("[HG DEBUG] No 'spawns' section found for arena " + arena.id);
            } else {
                for (String key : spawnsSec.getKeys(false)) {
                    ConfigurationSection spawnSec = spawnsSec.getConfigurationSection(key);

                    if (spawnSec == null) {
                        Bukkit.getLogger().warning("[HG DEBUG] spawnSec NULL for key=" + key);
                        continue;
                    }

                    Bukkit.getLogger().info("[HG DEBUG] Reading spawn key=" + key);

                    Location loc = readLocation(spawnSec, arena.worldName);

                    if (loc == null) {
                        Bukkit.getLogger().warning("[HG DEBUG] Location NULL for key=" + key);
                        continue;
                    }

                    arena.playerSpawns.add(loc);
                }
            }
            arenas.put(arena.id.toLowerCase(), arena);

            Bukkit.getLogger().info("[HG DEBUG] Loaded arena " + arena.id
                    + " world=" + arena.worldName
                    + " spawns=" + arena.playerSpawns.size()
                    + " lobby=" + (arena.lobbySpawn != null)
                    + " spectator=" + (arena.spectatorSpawn != null));
        }

    }

    private Location readLocation(ConfigurationSection sec, String defaultWorldName) {
        if (sec == null) return null;

        String worldName = sec.getString("world", defaultWorldName);
        if (worldName == null || worldName.isBlank()) {
            Bukkit.getLogger().warning("[HG DEBUG] Missing world name in location section.");
            return null;
        }

        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            world = Bukkit.createWorld(new WorldCreator(worldName));
        }

        if (world == null) {
            Bukkit.getLogger().warning("[HG DEBUG] World STILL not found for location load: " + worldName);
            return null;
        }

        double x = sec.getDouble("x");
        double y = sec.getDouble("y");
        double z = sec.getDouble("z");
        float yaw = (float) sec.getDouble("yaw", 0.0);
        float pitch = (float) sec.getDouble("pitch", 0.0);

        return new Location(world, x, y, z, yaw, pitch);
    }
}
