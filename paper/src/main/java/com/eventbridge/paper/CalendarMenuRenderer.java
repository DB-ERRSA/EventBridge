package com.eventbridge.paper;

import com.eventbridge.common.model.EventSummary;
import com.eventbridge.common.net.payload.EventCalendarSnapshot;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class CalendarMenuRenderer {
    private CalendarMenuRenderer() {}

    private static final int[] RUNNING_SLOTS  = {10, 11, 12, 13, 14, 15, 16};
    private static final int[] UPCOMING_SLOTS = {28, 29, 30, 31, 32, 33, 34};

    public static void render(Inventory inv, EventCalendarSnapshot snap, boolean viewerIsAdmin) {
        inv.clear();
        fillBorder(inv, Material.BLACK_STAINED_GLASS_PANE);

        renderNav(inv, viewerIsAdmin);

        inv.setItem(4, header("§dEvent Calendar", Material.CLOCK));
        inv.setItem(19, header("§aRunning Now", Material.BEACON));
        inv.setItem(37, header("§bUpcoming / Paused", Material.AMETHYST_SHARD));

        int r = 0;
        if (snap.running != null) {
            for (EventSummary ev : snap.running) {
                if (ev == null || r >= RUNNING_SLOTS.length) break;
                inv.setItem(RUNNING_SLOTS[r++], eventItem(ev, snap.nowEpochMillis, viewerIsAdmin));
            }
        }

        int u = 0;
        if (snap.upcoming != null) {
            for (EventSummary ev : snap.upcoming) {
                if (ev == null || u >= UPCOMING_SLOTS.length) break;
                inv.setItem(UPCOMING_SLOTS[u++], eventItem(ev, snap.nowEpochMillis, viewerIsAdmin));
            }
        }
    }

    private static ItemStack header(String name, Material mat) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(name);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack eventItem(EventSummary ev, long now, boolean viewerIsAdmin) {
        String statusText = (ev.status == null) ? "UNKNOWN" : ev.status.name();

        Material itemMaterial =
                "RUNNING".equalsIgnoreCase(statusText) ? Material.BEACON :
                        "PAUSED".equalsIgnoreCase(statusText) ? Material.CLOCK :
                                "CANCELLED".equalsIgnoreCase(statusText) ? Material.BARRIER :
                                        "ENDED".equalsIgnoreCase(statusText) ? Material.GRAY_DYE :
                                                Material.AMETHYST_SHARD;

        String titleColor =
                "RUNNING".equalsIgnoreCase(statusText) ? "§d" :
                        "PAUSED".equalsIgnoreCase(statusText) ? "§6" :
                                "CANCELLED".equalsIgnoreCase(statusText) ? "§c" :
                                        "ENDED".equalsIgnoreCase(statusText) ? "§7" :
                                                "§b";

        String statusColor =
                "RUNNING".equalsIgnoreCase(statusText) ? "§a" :
                        "PAUSED".equalsIgnoreCase(statusText) ? "§6" :
                                "SCHEDULED".equalsIgnoreCase(statusText) ? "§e" :
                                        "CANCELLED".equalsIgnoreCase(statusText) ? "§c" :
                                                "ENDED".equalsIgnoreCase(statusText) ? "§7" : "§f";

        ItemStack it = new ItemStack(itemMaterial);
        ItemMeta im = it.getItemMeta();
        if (im == null) return it;

        im.setDisplayName(titleColor + safe(ev.name));

        List<String> lore = new ArrayList<>();
        lore.add("§7Server: §f" + safe(ev.serverName));
        lore.add("§7Game: §f" + safe(ev.gameType));
        lore.add("§7Status: " + statusColor + statusText);

        if ("SCHEDULED".equalsIgnoreCase(statusText)) {
            lore.add("§7Starts in: §f" + formatRelativeTime(ev.startEpochMillis, now));
        } else if ("PAUSED".equalsIgnoreCase(statusText)) {
            lore.add("§7Paused — ready to resume");
        } else if ("RUNNING".equalsIgnoreCase(statusText)) {
            lore.add("§7Event currently active");
        } else if ("CANCELLED".equalsIgnoreCase(statusText)) {
            lore.add("§7This event was cancelled");
        } else if ("ENDED".equalsIgnoreCase(statusText)) {
            lore.add("§7This event has ended");
        }

        lore.add("§8");
        lore.add("§fLMB: §bView details");

        if (viewerIsAdmin) {
            lore.add("§8");
            lore.add("§fLMB: §bView details");

            if ("RUNNING".equalsIgnoreCase(statusText)) {
                lore.add("§fShift+RMB: §6Pause");
                lore.add("§fShift+LMB: §cCancel");
            } else if ("SCHEDULED".equalsIgnoreCase(statusText) || "PAUSED".equalsIgnoreCase(statusText)) {
                lore.add("§fRMB: §aStart / Resume");
                lore.add("§fShift+LMB: §cCancel");
            }
        }

        if (ev.id != null && !ev.id.isBlank()) {
            im.getPersistentDataContainer().set(
                    EventBridgeKeys.EVENT_ID,
                    PersistentDataType.STRING,
                    ev.id
            );
        }
        im.getPersistentDataContainer().set(
                EventBridgeKeys.ACTION,
                PersistentDataType.STRING,
                "OPEN_EVENT_DETAILS"
        );

        if (ev.runtimePhase != null) {
            lore.add("§8");
            lore.add("§dLive Runtime");
            lore.add("§7Phase: §f" + ev.runtimePhase);

            if (ev.runtimeCountdownSeconds != null && ev.runtimeCountdownSeconds > 0) {
                lore.add("§7Countdown: §e" + ev.runtimeCountdownSeconds + "s");
            }

            if (ev.runtimeAlivePlayers != null) {
                lore.add("§7Alive: §a" + ev.runtimeAlivePlayers);
            }

            if (ev.runtimeEliminatedPlayers != null) {
                lore.add("§7Eliminated: §c" + ev.runtimeEliminatedPlayers);
            }

            if (ev.runtimeWinner != null && !ev.runtimeWinner.isBlank()) {
                lore.add("§7Winner: §6" + ev.runtimeWinner);
            }
        }

        im.setLore(lore);
        it.setItemMeta(im);
        return it;
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "Unknown" : s;
    }

    private static void renderNav(Inventory inv, boolean viewerIsAdmin) {
        inv.setItem(45, tabItem("Servers", false, "OPEN_SERVERS"));
        inv.setItem(49, tabItem("Calendar", true, "OPEN_CALENDAR"));

        if (viewerIsAdmin) {
            inv.setItem(53, tabItem("Admin", false, "OPEN_ADMIN"));
        }
    }

    private static ItemStack tabItem(String name, boolean active, String action) {
        Material mat = active ? Material.LIME_DYE : Material.GRAY_DYE;
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName((active ? "§a" : "§7") + name);
            im.getPersistentDataContainer().set(
                    EventBridgeKeys.ACTION,
                    PersistentDataType.STRING,
                    action
            );
            it.setItemMeta(im);
        }
        return it;
    }

    private static String formatRelativeTime(long epochMillis, long now) {
        if (epochMillis <= 0L) return "(unset)";

        long diff = epochMillis - now;
        if (diff <= 0L) return "now";

        long mins = diff / 60000L;
        long hours = mins / 60L;

        if (hours > 0L) {
            long rem = mins % 60L;
            return rem == 0L ? hours + "h" : hours + "h " + rem + "m";
        }

        return mins + "m";
    }

    private static void fillBorder(Inventory inv, Material mat) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(" ");
            it.setItemMeta(im);
        }

        for (int s = 0; s <= 8; s++) inv.setItem(s, it);
        for (int s = 45; s <= 53; s++) inv.setItem(s, it);

        for (int r = 1; r <= 4; r++) {
            inv.setItem(r * 9, it);
            inv.setItem(r * 9 + 8, it);
        }
    }
}
