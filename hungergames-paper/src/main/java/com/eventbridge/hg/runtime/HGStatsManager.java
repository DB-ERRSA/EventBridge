package com.eventbridge.hg.runtime;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class HGStatsManager {

    private final File file;
    private YamlConfiguration cfg;

    public HGStatsManager(File dataFolder) {
        this.file = new File(dataFolder, "stats.yml");
    }

    public void load() {
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (IOException ignored) {}
        }

        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException ex) {
            Bukkit.getLogger().warning("[HG] Failed to save stats.yml: " + ex.getMessage());
        }
    }

    public void recordGame(Player p, int kills, boolean won, int placement) {
        if (p == null) return;

        String path = "players." + p.getUniqueId();

        cfg.set(path + ".name", p.getName());
        cfg.set(path + ".gamesPlayed", getGamesPlayed(p.getUniqueId()) + 1);
        cfg.set(path + ".kills", getKills(p.getUniqueId()) + kills);

        if (!won) {
            cfg.set(path + ".deaths", getDeaths(p.getUniqueId()) + 1);
        }

        if (won) {
            cfg.set(path + ".wins", getWins(p.getUniqueId()) + 1);
        }

        int currentBest = getBestPlacement(p.getUniqueId());
        if (currentBest <= 0 || placement < currentBest) {
            cfg.set(path + ".bestPlacement", placement);
        }

        save();
    }

    public int getWins(UUID uuid) {
        return cfg.getInt("players." + uuid + ".wins", 0);
    }

    public int getKills(UUID uuid) {
        return cfg.getInt("players." + uuid + ".kills", 0);
    }

    public int getDeaths(UUID uuid) {
        return cfg.getInt("players." + uuid + ".deaths", 0);
    }

    public int getGamesPlayed(UUID uuid) {
        return cfg.getInt("players." + uuid + ".gamesPlayed", 0);
    }

    public int getBestPlacement(UUID uuid) {
        return cfg.getInt("players." + uuid + ".bestPlacement", 0);
    }

    public double getKd(UUID uuid) {
        int deaths = getDeaths(uuid);
        if (deaths <= 0) return getKills(uuid);
        return (double) getKills(uuid) / deaths;
    }
}