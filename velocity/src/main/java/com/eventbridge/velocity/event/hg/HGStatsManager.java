package com.eventbridge.velocity.event.hg;

import com.eventbridge.common.net.payload.EventRuntimeComplete;
import com.eventbridge.common.runtime.GameResult;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import org.slf4j.Logger;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class HGStatsManager {

    private final Path file;
    private final Logger logger;
    private ConfigurationNode root;

    public HGStatsManager(Path dataDir, Logger logger) {
        this.file = dataDir.resolve("hg-stats.yml");
        this.logger = logger;
    }

    public void load() {
        try {
            Files.createDirectories(file.getParent());
            YamlConfigurationLoader loader = loader();
            root = loader.load();
        } catch (Exception ex) {
            logger.warn("Failed to load hg-stats.yml", ex);
        }
    }

    public void save() {
        try {
            loader().save(root);
        } catch (Exception ex) {
            logger.warn("Failed to save hg-stats.yml", ex);
        }
    }

    private YamlConfigurationLoader loader() {
        return YamlConfigurationLoader.builder()
                .path(file)
                .build();
    }

    public void recordComplete(EventRuntimeComplete complete, ProxyServer proxy) {
        if (complete == null) return;

        if (!complete.statsEligible || !complete.endedNaturally || complete.cancelledByAdmin) {
            return;
        }

        if (complete.placementByPlayer == null) return;

        for (Map.Entry<String, Integer> entry : complete.placementByPlayer.entrySet()) {
            UUID uuid;
            try {
                uuid = UUID.fromString(entry.getKey());
            } catch (Exception ignored) {
                continue;
            }

            int placement = entry.getValue() == null ? 0 : entry.getValue();
            int kills = complete.killsByPlayer == null
                    ? 0
                    : complete.killsByPlayer.getOrDefault(entry.getKey(), 0);

            boolean won = placement == 1;

            String name = proxy.getPlayer(uuid)
                    .map(p -> p.getUsername())
                    .orElse(root.node("players", uuid.toString(), "name").getString("Unknown"));

            recordGame(uuid, name, kills, won, placement);
        }

        save();
    }

    private void recordGame(UUID uuid, String name, int kills, boolean won, int placement) {
        try {
            String id = uuid.toString();

            ConfigurationNode node = root.node("players", id);

            node.node("name").set(name);
            node.node("gamesPlayed").set(node.node("gamesPlayed").getInt(0) + 1);
            node.node("kills").set(node.node("kills").getInt(0) + kills);

            if (!won) {
                node.node("deaths").set(node.node("deaths").getInt(0) + 1);
            }

            if (won) {
                node.node("wins").set(node.node("wins").getInt(0) + 1);
            }

            int currentBest = node.node("bestPlacement").getInt(0);
            if (currentBest <= 0 || placement < currentBest) {
                node.node("bestPlacement").set(placement);
            }
        } catch (Exception ex) {
            logger.warn("Failed to record HG stats for {}", uuid, ex);
        }
    }

    public void recordResult(GameResult result, ProxyServer proxy) {
        if (result == null) return;

        if (!result.statsEligible || !result.endedNaturally || result.cancelledByAdmin) {
            return;
        }

        if (result.placementByPlayer == null) return;

        for (Map.Entry<String, Integer> entry : result.placementByPlayer.entrySet()) {
            UUID uuid;
            try {
                uuid = UUID.fromString(entry.getKey());
            } catch (Exception ignored) {
                continue;
            }

            int placement = entry.getValue() == null ? 0 : entry.getValue();
            int kills = result.killsByPlayer == null
                    ? 0
                    : result.killsByPlayer.getOrDefault(entry.getKey(), 0);

            boolean won = placement == 1;

            String name = proxy.getPlayer(uuid)
                    .map(Player::getUsername)
                    .orElse(root.node("players", uuid.toString(), "name").getString("Unknown"));

            recordGame(uuid, name, kills, won, placement);
        }

        save();
    }

    public String formatLeaderboard(String stat, int limit) {
        String normalized = stat == null ? "wins" : stat.toLowerCase();

        List<Entry> entries = new ArrayList<>();

        ConfigurationNode players = root.node("players");
        if (players.virtual()) {
            return "§cNo HG stats found yet.";
        }

        for (Map.Entry<Object, ? extends ConfigurationNode> raw : players.childrenMap().entrySet()) {
            String uuid = String.valueOf(raw.getKey());
            ConfigurationNode node = raw.getValue();

            String name = node.node("name").getString(uuid);

            int wins = node.node("wins").getInt(0);
            int kills = node.node("kills").getInt(0);
            int deaths = node.node("deaths").getInt(0);
            int games = node.node("gamesPlayed").getInt(0);
            int best = node.node("bestPlacement").getInt(0);

            double value;

            switch (normalized) {
                case "kills" -> value = kills;
                case "deaths" -> value = deaths;
                case "games", "played", "gamesplayed" -> value = games;
                case "kd", "kdr" -> value = deaths <= 0 ? kills : (double) kills / deaths;
                case "best", "placement", "bestplacement" -> value = best <= 0 ? 999999 : best;
                case "wins" -> value = wins;
                default -> value = wins;
            }

            entries.add(new Entry(name, wins, kills, deaths, games, best, value));
        }

        boolean ascending = normalized.equals("best")
                || normalized.equals("placement")
                || normalized.equals("bestplacement");

        entries.sort(ascending
                ? Comparator.comparingDouble(e -> e.value)
                : Comparator.comparingDouble((Entry e) -> e.value).reversed()
        );

        String title = switch (normalized) {
            case "kills" -> "Kills";
            case "deaths" -> "Deaths";
            case "games", "played", "gamesplayed" -> "Games Played";
            case "kd", "kdr" -> "K/D";
            case "best", "placement", "bestplacement" -> "Best Placement";
            default -> "Wins";
        };

        StringBuilder sb = new StringBuilder();
        sb.append("§8§m--------------------------\n");
        sb.append("§d§lHG Leaderboard §7(").append(title).append(")\n");

        int shown = 0;
        for (Entry e : entries) {
            if (shown >= limit) break;

            if (ascending && e.value >= 999999) continue;

            shown++;

            String valueText = switch (normalized) {
                case "kd", "kdr" -> String.format("%.2f", e.value);
                case "best", "placement", "bestplacement" -> e.bestPlacement <= 0 ? "N/A" : "#" + e.bestPlacement;
                default -> String.valueOf((int) e.value);
            };

            sb.append("§e#").append(shown)
                    .append(" §f").append(e.name)
                    .append(" §7- §a").append(valueText)
                    .append("\n");
        }

        if (shown == 0) {
            sb.append("§7No entries yet.\n");
        }

        sb.append("§8§m--------------------------");

        return sb.toString();
    }

    private record Entry(
            String name,
            int wins,
            int kills,
            int deaths,
            int gamesPlayed,
            int bestPlacement,
            double value
    ) {}

    public String formatStats(UUID uuid) {
        ConfigurationNode node = root.node("players", uuid.toString());

        int wins = node.node("wins").getInt(0);
        int kills = node.node("kills").getInt(0);
        int deaths = node.node("deaths").getInt(0);
        int games = node.node("gamesPlayed").getInt(0);
        int best = node.node("bestPlacement").getInt(0);

        double kd = deaths <= 0 ? kills : (double) kills / deaths;

        return """
                §8§m--------------------------
                §d§lHunger Games Stats
                §7Wins: §6%s
                §7Kills: §c%s
                §7Deaths: §f%s
                §7Games Played: §b%s
                §7K/D: §a%.2f
                §7Best Placement: §f%s
                §8§m--------------------------
                """.formatted(
                wins,
                kills,
                deaths,
                games,
                kd,
                best <= 0 ? "N/A" : "#" + best
        );
    }
}