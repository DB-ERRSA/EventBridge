package com.eventbridge.paper;

import com.eventbridge.common.net.payload.GameProviderDescriptor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

public final class EventWizardChatListener implements Listener {

    private final EventBridgePaper plugin;

    public EventWizardChatListener(EventBridgePaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        PendingEventChatInput pending = plugin.getPendingEventChat(p);
        if (pending == null) return;

        e.setCancelled(true);

        String msg = e.getMessage().trim();
        EventWizardSession s = plugin.getWizardSession(p);

        if (msg.equalsIgnoreCase("cancel")) {
            plugin.clearPendingEventChat(p);
            p.sendMessage("§7Event input cancelled.");

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (s == null) {
                    p.sendMessage("§cNo wizard session found.");
                    return;
                }

                if ("EVENT_PARAM".equalsIgnoreCase(pending.kind)) {
                    GameProviderDescriptor provider = plugin.findProviderDescriptor(s.gameType);
                    if (provider != null) {
                        plugin.openEventWizardParamsMenu(p, provider);
                    } else {
                        plugin.openEventWizardBasicsMenu(p);
                    }
                    return;
                }

                if ("START_TIME_MINUTES".equalsIgnoreCase(pending.kind)) {
                    plugin.openStartTimeMenu(p);
                    return;
                }

                plugin.openEventWizardBasicsMenu(p);
            });
            return;
        }

        plugin.clearPendingEventChat(p);

        if (s == null) {
            p.sendMessage("§cNo wizard session found.");
            return;
        }

        if ("EVENT_NAME".equalsIgnoreCase(pending.kind)) {
            s.eventName = msg;
            p.sendMessage("§aEvent name set to: §f" + msg);

            Bukkit.getScheduler().runTask(plugin, () -> plugin.openEventWizardBasicsMenu(p));
            return;
        }

        if ("EVENT_DESCRIPTION".equalsIgnoreCase(pending.kind)) {
            s.description = msg;
            p.sendMessage("§aDescription updated.");

            Bukkit.getScheduler().runTask(plugin, () -> plugin.openEventWizardBasicsMenu(p));
            return;
        }

        if ("START_TIME_MINUTES".equalsIgnoreCase(pending.kind)) {
            long minutes;
            try {
                minutes = Long.parseLong(msg);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cPlease enter a whole number of minutes.");
                Bukkit.getScheduler().runTask(plugin, () -> plugin.openStartTimeMenu(p));
                return;
            }

            if (minutes < 0) {
                p.sendMessage("§cMinutes cannot be negative.");
                Bukkit.getScheduler().runTask(plugin, () -> plugin.openStartTimeMenu(p));
                return;
            }

            s.startDelayMinutes = (int) minutes;
            s.startEpochMillis = 0L;
            p.sendMessage("§aStart time set to §f" + minutes + " §aminutes after confirmation.");

            Bukkit.getScheduler().runTask(plugin, () -> plugin.openEventWizardBasicsMenu(p));
            return;
        }

        if ("EVENT_PARAM".equalsIgnoreCase(pending.kind)) {
            if (pending.paramKey == null || pending.paramKey.isBlank()) {
                p.sendMessage("§cNo parameter key found.");
                Bukkit.getScheduler().runTask(plugin, () -> {
                    GameProviderDescriptor provider = plugin.findProviderDescriptor(s.gameType);
                    if (provider != null) {
                        plugin.openEventWizardParamsMenu(p, provider);
                    } else {
                        plugin.openEventWizardBasicsMenu(p);
                    }
                });
                return;
            }

            s.params.put(pending.paramKey, msg);
            p.sendMessage("§aSet §f" + pending.paramKey + " §ato §f" + msg);

            Bukkit.getScheduler().runTask(plugin, () -> {
                GameProviderDescriptor provider = plugin.findProviderDescriptor(s.gameType);
                if (provider != null) {
                    plugin.openEventWizardParamsMenu(p, provider);
                } else {
                    plugin.openEventWizardBasicsMenu(p);
                }
            });
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> plugin.openEventWizardBasicsMenu(p));
    }
}