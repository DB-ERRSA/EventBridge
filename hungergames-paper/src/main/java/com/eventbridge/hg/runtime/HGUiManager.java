package com.eventbridge.hg.runtime;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

public final class HGUiManager {

    private final HungerGamesPaper plugin;
    private BossBar bossBar;

    public HGUiManager(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    public void showBossbar(String title, float progress, BossBar.Color color) {
        hideBossbar();

        bossBar = BossBar.bossBar(
                Component.text(title),
                clamp(progress),
                color,
                BossBar.Overlay.PROGRESS
        );

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bossBar);
        }
    }

    public void updateBossbar(String title, float progress, BossBar.Color color) {
        if (bossBar == null) {
            showBossbar(title, progress, color);
            return;
        }

        bossBar.name(Component.text(title));
        bossBar.progress(clamp(progress));
        bossBar.color(color);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bossBar);
        }
    }

    public void hideBossbar() {
        if (bossBar == null) return;

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.hideBossBar(bossBar);
        }

        bossBar = null;
    }

    public void updateSidebar(String phase) {
        HGMatchRuntime match = plugin.activeMatch();
        HGArenaDefinitionPaper arena = plugin.currentArena();
        if (match == null) return;

        for (Player p : Bukkit.getOnlinePlayers()) {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = board.registerNewObjective(
                    "hg",
                    Criteria.DUMMY,
                    ChatColor.LIGHT_PURPLE + "Hunger Games"
            );

            obj.setDisplaySlot(DisplaySlot.SIDEBAR);

            int score = 8;

            addLine(obj, ChatColor.GRAY + "Phase: " + ChatColor.WHITE + phase, score--);
            addLine(obj, ChatColor.GRAY + "Alive: " + ChatColor.GREEN + match.alivePlayers.size(), score--);
            addLine(obj, ChatColor.GRAY + "Eliminated: " + ChatColor.RED + match.eliminatedPlayers.size(), score--);
            addLine(obj, ChatColor.GRAY + "Spectators: " + ChatColor.AQUA + match.spectators.size(), score--);
            addLine(obj, ChatColor.GRAY + "Arena: " + ChatColor.WHITE + (arena == null ? "Unknown" : arena.id), score--);

            p.setScoreboard(board);

            if (match.spectators.contains(p.getUniqueId())) {
                p.sendActionBar(Component.text(
                        "§7Spectating §8| §a" + match.alivePlayers.size() + " §7players remain"
                ));
            }
        }
    }

    public void sendActionbar(String text) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendActionBar(Component.text(text));
        }
    }

    public void clearUi() {
        hideBossbar();

        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setScoreboard(main);
        }
    }

    private void addLine(Objective obj, String text, int score) {
        obj.getScore(text).setScore(score);
    }

    private float clamp(float value) {
        if (value < 0.0f) return 0.0f;
        if (value > 1.0f) return 1.0f;
        return value;
    }
}