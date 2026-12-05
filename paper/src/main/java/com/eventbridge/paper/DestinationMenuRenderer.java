package com.eventbridge.paper;

import com.eventbridge.common.model.ServerInfo;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class DestinationMenuRenderer {
    private DestinationMenuRenderer() {}

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    public static void render(Inventory inv, FileConfiguration cfg, String serverName) {
        render(inv, cfg, serverName, null, false, null);
    }

    public static void render(Inventory inv, FileConfiguration cfg, String serverName, ServerInfo server, boolean adminMode) {
        render(inv, cfg, serverName, server, adminMode, null);
    }

    public static void render(Inventory inv, FileConfiguration cfg, String serverName, ServerInfo server,
                              boolean adminMode, EventBridgeDestinationMenuHolder menuHolder) {
        inv.clear();
        fillBorder(inv, adminMode);

        ConfigurationSection destinations = cfg.getConfigurationSection("navigation.servers." + serverName + ".destinations");
        int slotIndex = 0;

        if (destinations != null) {
            for (String id : destinations.getKeys(false)) {
                if (slotIndex >= SLOTS.length) break;

                ConfigurationSection d = destinations.getConfigurationSection(id);
                if (d == null) continue;
                String visibility = d.getString("visibility", d.getBoolean("visible", true) ? "PUBLIC" : "HIDDEN");
                boolean accessAllowed = server == null || server.worldAccess == null || server.worldAccess.getOrDefault(id, true);
                if (!adminMode) {
                    if ("HIDDEN".equalsIgnoreCase(visibility)) continue;
                    if ("ACCESS_ONLY".equalsIgnoreCase(visibility) && !accessAllowed) continue;
                }

                boolean configuredOpen = d.getBoolean("open", true);
                Boolean override = server != null && server.worldOpenOverrides != null
                        ? server.worldOpenOverrides.get(id)
                        : null;
                boolean open = override != null ? override : configuredOpen;

                String world = d.getString("world", id);
                String displayName = d.getString("display-name", id);
                String iconName = d.getString("icon", open ? "ENDER_PEARL" : "BARRIER");
                Material icon;
                try {
                    icon = Material.valueOf(iconName.toUpperCase());
                } catch (IllegalArgumentException ex) {
                    icon = open ? Material.ENDER_PEARL : Material.BARRIER;
                }

                ItemStack item = new ItemStack(open ? icon : Material.BARRIER);
                ItemMeta meta = item.getItemMeta();
                if (meta == null) continue;

                meta.setDisplayName((open ? "§b" : "§8") + displayName);
                List<String> lore = new ArrayList<>();
                for (String line : d.getStringList("lore")) {
                    lore.add(color(line));
                }
                if (!lore.isEmpty()) lore.add("§8");
                lore.add("§8" + (world == null ? id : world) + " §7• " + (open ? "§aOpen" : "§cClosed"));
                boolean worldWhitelist = server != null && server.worldWhitelistEnabled != null
                        && server.worldWhitelistEnabled.getOrDefault(id, false);
                lore.add(worldWhitelist ? "§6Private" : "§aPublic");
                boolean protectedOpen = cfg.getBoolean("protections.worlds." + serverName + "." + id + ".always-open", false);
                boolean protectedPublic = cfg.getBoolean("protections.worlds." + serverName + "." + id + ".always-public", false);
                if (adminMode && (protectedOpen || protectedPublic)) {
                    lore.add("§c§lProtected: §c" + (protectedOpen && protectedPublic ? "Close, Private"
                            : protectedOpen ? "Close" : "Private"));
                }
                if (override != null) lore.add("§8Override active");
                if (adminMode) {
                    int selected = menuHolder == null ? 0 : menuHolder.selection(id);
                    String[] actions = { (open ? "Close world" : "Open world"),
                            (worldWhitelist ? "Disable Whitelist" : "Enable Whitelist"), "View approved list" };
                    boolean[] locked = {open && protectedOpen, !worldWhitelist && protectedPublic, false};
                    lore.add("§8RMB: Next §7| §8LMB: Apply");
                    java.util.List<Integer> available = EventBridgeDestinationMenuHolder.actions(protectedPublic);
                    for (int i = 0; i < available.size(); i++) {
                        int action = available.get(i);
                        lore.add((selected == i ? "§e➤ " : "§9  ") + actions[action] + (locked[action] ? " §c[Locked]" : ""));
                    }
                } else {
                    lore.add(open ? "§fClick to join" : "§8Unavailable");
                }
                meta.setLore(lore);

                meta.getPersistentDataContainer().set(
                        EventBridgeKeys.ACTION,
                        PersistentDataType.STRING,
                        adminMode ? "ADMIN_TOGGLE_DESTINATION" : "JOIN_DESTINATION"
                );
                meta.getPersistentDataContainer().set(EventBridgeKeys.SERVER_ID, PersistentDataType.STRING, serverName);
                meta.getPersistentDataContainer().set(EventBridgeKeys.DESTINATION_ID, PersistentDataType.STRING, id);
                meta.getPersistentDataContainer().set(EventBridgeKeys.WORLD_ID, PersistentDataType.STRING, world == null ? id : world);
                meta.getPersistentDataContainer().set(EventBridgeKeys.WORLD_OPEN, PersistentDataType.BYTE, (byte) (open ? 1 : 0));
                item.setItemMeta(meta);
                inv.setItem(SLOTS[slotIndex++], item);
            }
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.setDisplayName(adminMode ? "§7Back to Admin" : "§7Back to Servers");
            backMeta.getPersistentDataContainer().set(
                    EventBridgeKeys.ACTION,
                    PersistentDataType.STRING,
                    adminMode ? "BACK_TO_ADMIN" : "BACK_TO_SERVERS"
            );
            back.setItemMeta(backMeta);
        }
        inv.setItem(49, back);
    }

    private static void fillBorder(Inventory inv, boolean adminMode) {
        ItemStack filler = new ItemStack(adminMode ? Material.RED_STAINED_GLASS_PANE : Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            filler.setItemMeta(meta);
        }
        for (int s = 0; s <= 8; s++) inv.setItem(s, filler);
        for (int s = 45; s <= 53; s++) inv.setItem(s, filler);
        for (int r = 1; r <= 4; r++) {
            inv.setItem(r * 9, filler);
            inv.setItem(r * 9 + 8, filler);
        }
    }

    private static String color(String s) {
        return s == null ? "" : s.replace('&', '§');
    }
}
