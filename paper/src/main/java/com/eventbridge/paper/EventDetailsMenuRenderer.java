package com.eventbridge.paper;

import com.eventbridge.common.model.EventSummary;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import com.eventbridge.common.net.payload.EventSignupStatusSnapshot;

public final class EventDetailsMenuRenderer {
    private EventDetailsMenuRenderer() {}

    public static void render(Inventory inv, EventSummary ev, boolean viewerIsAdmin, EventSignupStatusSnapshot signup) {
        inv.clear();
        fillBorder(inv);

        String statusText = ev.status == null ? "UNKNOWN" : ev.status.name();
        boolean running = "RUNNING".equalsIgnoreCase(statusText);
        boolean paused = "PAUSED".equalsIgnoreCase(statusText);
        boolean scheduled = "SCHEDULED".equalsIgnoreCase(statusText);
        boolean cancelled = "CANCELLED".equalsIgnoreCase(statusText);
        boolean ended = "ENDED".equalsIgnoreCase(statusText);

        inv.setItem(4, item(Material.BOOK, "§dEvent Details", List.of()));

        inv.setItem(19, item(Material.NAME_TAG, "§bName", List.of("§7" + safe(ev.name))));
        inv.setItem(20, item(Material.ENDER_PEARL, "§bServer", List.of("§7" + safe(ev.serverName))));
        inv.setItem(21, item(Material.BEACON, "§dGame", List.of("§7" + safe(ev.gameType))));
        inv.setItem(22, item(Material.CLOCK, "§6Status", List.of("§7" + statusText)));
        inv.setItem(23, item(Material.CLOCK, "§eStart", List.of("§7" + formatRelativeTime(ev.startEpochMillis))));

        inv.setItem(31, item(Material.WRITABLE_BOOK, "§eDescription", wrapDescription(ev.description)));

        inv.setItem(45, back("Back to Calendar", "BACK_TO_CALENDAR"));

        if (running) {
            inv.setItem(49, joinButton(ev.id));
        } else if (scheduled) {
            if (ev.signupEnabled) {
                boolean signedUp = signup != null && signup.viewerSignedUp;
                int count = signup == null ? ev.signedUpCount : signup.signedUpCount;
                Integer cap = signup == null ? ev.signupCap : signup.signupCap;

                inv.setItem(49, signedUp ? leaveSignupButton(ev.id, count, cap) : signupButton(ev.id, count, cap));
            } else {
                inv.setItem(49, item(Material.CLOCK, "§eStarts Soon", List.of("§7Starts in " + formatRelativeTime(ev.startEpochMillis))));
            }
        }

        if (viewerIsAdmin) {
            inv.setItem(53, adminControlButton(ev.id));
        }

        if (ev.runtimePhase != null) {
            inv.setItem(24, item(
                    Material.REDSTONE,
                    "§cLive Runtime",
                    List.of(
                            "§7Phase: §f" + safe(ev.runtimePhase),
                            "§7Alive: §f" + safeInt(ev.runtimeAlivePlayers),
                            "§7Eliminated: §f" + safeInt(ev.runtimeEliminatedPlayers),
                            "§7Spectators: §f" + safeInt(ev.runtimeSpectators),
                            ev.runtimeWinner != null
                                    ? "§7Winner: §f" + ev.runtimeWinner
                                    : "§7Winner: §8TBD"
                    )
            ));
        }

    }

    private static String safeInt(Integer i) {
        return i == null ? "0" : String.valueOf(i);
    }

    private static ItemStack leaveSignupButton(String eventId, int count, Integer cap) {
        ItemStack it = new ItemStack(Material.RED_DYE);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§cLeave Signup");
            im.setLore(List.of(
                    "§7Remove yourself from this event",
                    "§7Signed up: §f" + count + (cap != null && cap > 0 ? "§7/§f" + cap : "")
            ));
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_SIGNUP_REMOVE");
            im.getPersistentDataContainer().set(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING, eventId);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack joinButton(String eventId) {
        ItemStack it = new ItemStack(Material.LIME_DYE);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§aJoin Event");
            im.setLore(List.of(
                    "§7This event is live right now.",
                    "§8",
                    "§fClick: §7Connect to the event server"
            ));
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "JOIN_EVENT");
            im.getPersistentDataContainer().set(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING, eventId);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack signupButton(String eventId, int count, Integer cap) {
        ItemStack it = new ItemStack(Material.LIME_DYE);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§aSign Up");
            im.setLore(List.of(
                    "§7Reserve your spot for this event.",
                    "§7Signed up: §f" + count + (cap != null && cap > 0 ? "§7/§f" + cap : ""),
                    "§8",
                    "§fClick: §7Join signup"
            ));
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_SIGNUP");
            im.getPersistentDataContainer().set(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING, eventId);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack adminControlButton(String eventId) {
        ItemStack it = new ItemStack(Material.REDSTONE_TORCH);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§cAdmin Controls");
            im.setLore(List.of(
                    "§fLMB: §bView only",
                    "§fRMB: §aStart / Resume",
                    "§fShift+RMB: §6Pause",
                    "§fShift+LMB: §cCancel"
            ));
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_DETAILS_CONTROL");
            im.getPersistentDataContainer().set(EventBridgeKeys.EVENT_ID, PersistentDataType.STRING, eventId);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(name);
            im.setLore(lore);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack back(String name, String action) {
        ItemStack it = new ItemStack(Material.ARROW);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§e" + name);
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, action);
            it.setItemMeta(im);
        }
        return it;
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "(unset)" : s;
    }

    private static String formatRelativeTime(long epochMillis) {
        if (epochMillis <= 0L) return "(unset)";
        long diff = epochMillis - System.currentTimeMillis();
        if (diff <= 0L) return "now";
        long mins = diff / 60000L;
        long hours = mins / 60L;
        if (hours > 0L) {
            long rem = mins % 60L;
            return rem == 0L ? hours + "h" : hours + "h " + rem + "m";
        }
        return mins + "m";
    }

    private static List<String> wrapDescription(String description) {
        if (description == null || description.isBlank()) {
            return List.of("§7No description set.");
        }

        List<String> lines = new ArrayList<>();
        String text = description.trim();

        while (!text.isEmpty()) {
            int cut = Math.min(30, text.length());
            if (cut < text.length()) {
                int lastSpace = text.lastIndexOf(' ', cut);
                if (lastSpace > 0) cut = lastSpace;
            }
            lines.add("§7" + text.substring(0, cut).trim());
            text = text.substring(cut).trim();
        }

        return lines;
    }

    private static void fillBorder(Inventory inv) {
        ItemStack it = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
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