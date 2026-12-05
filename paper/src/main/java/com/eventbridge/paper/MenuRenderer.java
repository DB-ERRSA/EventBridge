package com.eventbridge.paper;

import com.eventbridge.common.model.ServerInfo;
import com.eventbridge.common.model.StateSnapshot;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import com.eventbridge.common.model.EventSummary;

public final class MenuRenderer {
    private MenuRenderer() {}

    // Nice grid slots (two rows)
    private static final int[] SERVER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    public enum MenuMode { PLAYER, ADMIN }

    public static void renderServers(
            Inventory inv,
            StateSnapshot snap,
            YamlConfiguration uiCfg,
            YamlConfiguration navigationCfg,
            MenuMode mode,
            boolean viewerIsAdmin,
            String hubServerName
    ) {
        inv.clear();
        fillBorder(inv, mode == MenuMode.ADMIN ? Material.RED_STAINED_GLASS_PANE : Material.BLACK_STAINED_GLASS_PANE);

        boolean isAdminMenu = (mode == MenuMode.ADMIN);

        // Optional nav tabs
        // Optional nav tabs
        if (viewerIsAdmin) {
            renderNav(
                    inv,
                    mode == MenuMode.PLAYER,
                    false,
                    mode == MenuMode.ADMIN,
                    true
            );
        } else {
            renderNav(
                    inv,
                    mode == MenuMode.PLAYER,
                    false,
                    false,
                    false
            );
        }

        Material openMat    = Material.valueOf(uiCfg.getString("theme.serverItemOpen", "ENDER_PEARL"));
        Material closedMat  = Material.valueOf(uiCfg.getString("theme.serverItemClosed", "REDSTONE_BLOCK"));
        Material offlineMat = Material.valueOf(uiCfg.getString("theme.serverItemOffline", "BARRIER"));

        String hubName = uiCfg.getString("kick.hub-server", "survival");

        int i = 0;
        for (ServerInfo si : snap.servers) {
            if (si == null || si.name == null) continue;
            if (i >= SERVER_SLOTS.length) break;

            boolean isHub = hubName != null && si.name.equalsIgnoreCase(hubServerName);

            // Choose material + title color up front
            Material mat;
            String titleColor;

            if (!si.online) {
                mat = offlineMat;
                titleColor = "§8";
            } else if (mode == MenuMode.PLAYER && !si.open) {
                // player view uses effective state
                mat = closedMat;
                titleColor = "§e";


            } else if (mode == MenuMode.ADMIN && !si.adminOpen) {
                // admin view uses policy state
                mat = closedMat;
                titleColor = "§e";


            } else {
                mat = openMat;
                titleColor = "§b";
            }

            // Make hub distinct (optional)
            if (isHub && si.online) {
                mat = Material.NETHER_STAR; // or BEACON
                titleColor = "§d";
            }

            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            if (meta == null) continue;

            meta.setDisplayName(titleColor + (si.displayName != null ? si.displayName : si.name));

            List<String> lore = new ArrayList<>();

            if (si.activeEvent != null) {
                lore.add("§aLive Event: §f" + si.activeEvent.name);
            } else if (si.upcomingEvent != null) {
                long diff = si.upcomingEvent.startEpochMillis - System.currentTimeMillis();
                long mins = diff / 60000L;

                lore.add("§eUpcoming: §f" + si.upcomingEvent.name);
                lore.add("§7Starts in: §f" + mins + "m");
            }

            if (si.activeEvent != null && si.activeEvent.name != null && !si.activeEvent.name.isBlank()) {
                lore.add("§7Event: §d" + si.activeEvent.name + " §7(§a" + si.activeEvent.status + "§7)");
            }

            if (si.activeEvent != null && si.activeEvent.status != null
                    && si.activeEvent.status.name().equalsIgnoreCase("RUNNING")
                    && si.online) {
                mat = Material.BEACON;
                titleColor = "§d";
            }

            if (!si.online) {
                lore.add("§7Status: §cOFFLINE");
                lore.add("§8No actions available.");
            } else if (mode == MenuMode.PLAYER) {
                lore.add("§7Status: " + (si.open ? "§aOpen" : "§cClosed"));
                lore.add("§7Access: " + (si.whitelistEnabled ? "§6Private" : "§aPublic"));
                lore.add("§7Players: §f" + si.playerCount);

                lore.add("§8");
                lore.add("§fClick: §7Connect");

                if (!si.open) lore.add("§8Closed (admins may still enter)");
            } else { // ADMIN
                lore.add("§7" + (si.adminOpen ? "§aOpen" : "§cClosed")
                        + " §8• §7" + (si.whitelistEnabled ? "§6Private" : "§aPublic")
                        + " §8• §f" + si.playerCount + " players");

                boolean protectedOpen = navigationCfg.getBoolean("protections.servers." + si.name + ".always-open", false);
                boolean protectedPublic = navigationCfg.getBoolean("protections.servers." + si.name + ".always-public", false);
                if (protectedOpen || protectedPublic) {
                    lore.add("§c§lProtected: §c" + (protectedOpen && protectedPublic ? "Close, Private"
                            : protectedOpen ? "Close" : "Private"));
                }
                EventBridgeAdminMenuHolder holder = inv.getHolder() instanceof EventBridgeAdminMenuHolder h ? h : null;
                int selected = holder == null ? 0 : holder.selection(si.name);
                String[] options = {
                    "Set " + (si.adminOpen ? "Closed" : "Open"),
                    "Set " + (si.whitelistEnabled ? "Public" : "Private"),
                    "Manage Worlds", "Manage Whitelist", "Kick Players"
                };
                boolean[] locked = {si.adminOpen && protectedOpen, !si.whitelistEnabled && protectedPublic, false, false, false};
                java.util.List<Integer> actions = EventBridgeAdminMenuHolder.actions(si.name, hubServerName, protectedPublic);
                lore.add("§8RMB: Next §7| §8LMB: Apply");
                for (int index = 0; index < actions.size(); index++) {
                    int option = actions.get(index);
                    lore.add((index == selected ? "§e➤ " : "§9  ") + options[option] + (locked[option] ? " §c[Locked]" : ""));
                }
            }

            // Glow only for admin menu (optional)
            boolean glow = (mode == MenuMode.ADMIN);
            setGlow(meta, glow);

            meta.setLore(lore);

            meta.getPersistentDataContainer().set(
                    EventBridgeKeys.SERVER_ID,
                    PersistentDataType.STRING,
                    si.name
            );

            if (mode == MenuMode.ADMIN) {
                inv.setItem(31, createEventButton());
            }

            item.setItemMeta(meta);
            inv.setItem(SERVER_SLOTS[i++], item);
        }
    }

    private static final int TAB_SERVERS  = 45;
    private static final int TAB_CALENDAR = 49;
    private static final int TAB_ADMIN    = 53;

    private static void renderNav(Inventory inv, boolean serversActive, boolean calendarActive, boolean adminActive, boolean showAdmin) {
        inv.setItem(TAB_SERVERS,  tabItem("Servers",  serversActive,  "OPEN_SERVERS"));
        inv.setItem(TAB_CALENDAR, tabItem("Calendar", calendarActive, "OPEN_CALENDAR"));

        if (showAdmin) {
            inv.setItem(TAB_ADMIN, tabItem("Admin", adminActive, "OPEN_ADMIN"));
        }
    }

    private static ItemStack createEventButton() {
        ItemStack it = new ItemStack(Material.AMETHYST_CLUSTER);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName("§dCreate Event");
            im.setLore(List.of(
                    "§7Start the event wizard",
                    "§8Pick server, game, and settings"
            ));
            im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "EVENT_WIZARD_OPEN");
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack tabItem(String name, boolean active, String action) {
        Material mat = active ? ("Admin".equals(name) ? Material.RED_DYE : Material.LIME_DYE) : Material.GRAY_DYE;
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName((active ? ("Admin".equals(name) ? "§c" : "§a") : "§7") + name);
        im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, action);
        it.setItemMeta(im);
        return it;
    }


    private static void setGlow(ItemMeta meta, boolean glow) {
        if (!glow) return;
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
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

