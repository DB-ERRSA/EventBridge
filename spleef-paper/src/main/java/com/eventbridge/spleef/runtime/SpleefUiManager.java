package com.eventbridge.spleef.runtime;

import com.eventbridge.spleef.SpleefPaper;
import com.eventbridge.spleef.arena.SpleefArenaDefinitionPaper;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

public final class SpleefUiManager {

    private final SpleefPaper plugin;
    private BossBar bossBar;

    public SpleefUiManager(SpleefPaper plugin) {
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
        SpleefMatchRuntime match = plugin.activeMatch();
        SpleefArenaDefinitionPaper arena = plugin.currentArena();
        if (match == null) return;

        for (Player p : Bukkit.getOnlinePlayers()) {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective obj = board.registerNewObjective(
                    "Spleef",
                    Criteria.DUMMY,
                    ChatColor.AQUA + "Spleef"
            );

            obj.setDisplaySlot(DisplaySlot.SIDEBAR);

            int score = 8;

            addLine(obj, ChatColor.GRAY + "Phase: " + ChatColor.WHITE + phase, score--);
            addLine(obj, ChatColor.GRAY + "Alive: " + ChatColor.GREEN + match.alivePlayers.size(), score--);
            addLine(obj, ChatColor.GRAY + "Eliminated: " + ChatColor.RED + match.eliminatedPlayers.size(), score--);
            addLine(obj, ChatColor.GRAY + "Arena: " + ChatColor.WHITE + (arena == null ? "Unknown" : arena.id), score--);

            p.setScoreboard(board);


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