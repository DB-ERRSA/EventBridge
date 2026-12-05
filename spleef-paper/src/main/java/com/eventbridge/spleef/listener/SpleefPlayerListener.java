package com.eventbridge.spleef.listener;

import com.eventbridge.spleef.SpleefPaper;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class SpleefPlayerListener implements Listener {

    private final SpleefPaper plugin;
    private final Set<UUID> frozen = new HashSet<>();

    public SpleefPlayerListener(SpleefPaper plugin) {
        this.plugin = plugin;
    }

    public void freeze(Player p) {
        frozen.add(p.getUniqueId());
    }

    public void unfreeze(Player p) {
        frozen.remove(p.getUniqueId());
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (e.getPlayer().getGameMode() == GameMode.SPECTATOR) return;
        if (!frozen.contains(e.getPlayer().getUniqueId())) return;
        if (e.getTo() == null) return;

        if (e.getFrom().getX() != e.getTo().getX()
                || e.getFrom().getZ() != e.getTo().getZ()) {
            e.setTo(new org.bukkit.Location(
                    e.getFrom().getWorld(),
                    e.getFrom().getX(),
                    e.getTo().getY(),
                    e.getFrom().getZ(),
                    e.getTo().getYaw(),
                    e.getTo().getPitch()
            ));
        }
    }
}