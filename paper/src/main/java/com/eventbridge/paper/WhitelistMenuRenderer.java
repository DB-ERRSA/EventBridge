package com.eventbridge.paper;

import com.eventbridge.common.net.payload.AdminWhitelistListSnapshot;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerProfile;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WhitelistMenuRenderer {
    private WhitelistMenuRenderer() {}
    public static void refresh(Inventory inv, String server) {
        refresh(inv, server, null);
    }
    public static void refresh(Inventory inv, String server, String destinationId) {
        if (inv == null || server == null) return;
        AdminWhitelistListSnapshot wl = LAST_SNAPSHOTS.get(scopeKey(server, destinationId));
        if (wl == null) return;
        render(inv, wl, server);
    }
    private static final Map<String, AdminWhitelistListSnapshot> LAST_SNAPSHOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, PlayerProfile> PROFILE_CACHE = new ConcurrentHashMap<>();
    // 4 clean rows (skipping borders)
    private static final int[] LIST_SLOTS = {
            10,11,12,13,14,15,16,
            19,20,21,22,23,24,25,
            28,29,30,31,32,33,34,
            37,38,39,40,41,42,43
    };

    public static void render(Inventory inv, AdminWhitelistListSnapshot wl, String serverName) {
        String destinationId = wl == null ? null : wl.destinationId;
        if (serverName != null && wl != null) {
            LAST_SNAPSHOTS.put(scopeKey(serverName, destinationId), wl);
        }

        inv.clear();



        fillBorder(inv, Material.BLACK_STAINED_GLASS_PANE);

        // "Title" item in the top-left border slot
        inv.setItem(0, labelItem(Material.NAME_TAG, "§bWhitelist: §f" + serverName + (destinationId == null || destinationId.isBlank() ? "" : " §8/ §f" + destinationId)));

        // Actions (consistent positions)
        inv.setItem(4,  actionItem(Material.LIME_DYE, "§aAdd player", "WL_ADD"));
        inv.setItem(45, actionItem(Material.ARROW, "§7Back", "WL_BACK"));

        if (wl == null || wl.uuids == null || wl.uuids.isEmpty()) {
            inv.setItem(22, labelItem(Material.BARRIER, "§7No one is whitelisted yet."));
            return;
        }

        int i = 0;
        for (String uuidStr : wl.uuids) {
            if (uuidStr == null || uuidStr.isBlank()) continue;
            if (i >= LIST_SLOTS.length) break;

            inv.setItem(LIST_SLOTS[i++], whitelistEntryHead(uuidStr));
        }

        if (wl.uuids.size() > LIST_SLOTS.length) {
            inv.setItem(53, labelItem(Material.PAPER, "§eToo many entries (§f" + wl.uuids.size() + "§e) — add paging later."));
        }
    }

    private static void fillBorder(Inventory inv, Material mat) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(" ");
            it.setItemMeta(im);
        }

        // top row + bottom row
        for (int s = 0; s <= 8; s++) inv.setItem(s, it);
        for (int s = 45; s <= 53; s++) inv.setItem(s, it);

        // left/right borders on middle rows
        for (int r = 1; r <= 4; r++) {
            inv.setItem(r * 9, it);
            inv.setItem(r * 9 + 8, it);
        }
    }

    private static ItemStack labelItem(Material mat, String name) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.setDisplayName(name);
            it.setItemMeta(im);
        }
        return it;
    }

    private static ItemStack actionItem(Material mat, String name, String action) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im == null) return it;

        im.setDisplayName(name);
        im.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, action);
        it.setItemMeta(im);
        return it;
    }

    private static ItemStack whitelistEntryHead(String uuidStr) {
        UUID uuid;
        try {
            uuid = UUID.fromString(uuidStr);
        } catch (Exception ex) {
            return labelItem(Material.PAPER, "§f" + uuidStr);
        }

        OfflinePlayer off = Bukkit.getOfflinePlayer(uuid);
        String name = off.getName();

        if (name == null || name.isBlank()) {
            name = uuidStr.substring(0, 8);
        }

        PlayerProfile cached = PROFILE_CACHE.get(uuid);

        if (cached != null) {
            return buildWhitelistHead(uuidStr, name, cached);
        }

        PlayerProfile profile = Bukkit.createPlayerProfile(uuid, name);

        profile.update().thenAccept(updated -> {
            if (updated == null) return;

            PROFILE_CACHE.put(uuid, updated);

            Bukkit.getScheduler().runTask(
                    JavaPlugin.getPlugin(EventBridgePaper.class),
                    () -> {
                        for (Player viewer : Bukkit.getOnlinePlayers()) {
                            InventoryView view = viewer.getOpenInventory();

                            if (!(view.getTopInventory().getHolder() instanceof EventBridgeWhitelistMenuHolder holder)) {
                                continue;
                            }

                            WhitelistMenuRenderer.refresh(view.getTopInventory(), holder.server, holder.destinationId);
                        }
                    }
            );
        });

        return loadingWhitelistHead(uuidStr, name);
    }

    private static ItemStack buildWhitelistHead(String uuidStr, String name, PlayerProfile profile) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta raw = it.getItemMeta();

        if (!(raw instanceof SkullMeta meta)) return it;

        meta.setOwnerProfile(profile);
        applyWhitelistMeta(meta, uuidStr, name);

        it.setItemMeta(meta);
        return it;
    }

    private static ItemStack loadingWhitelistHead(String uuidStr, String name) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta raw = it.getItemMeta();

        if (!(raw instanceof SkullMeta meta)) return it;

        meta.setDisplayName("§f" + name);
        meta.setLore(List.of("§7Loading skin...", "§7Click to remove from whitelist"));

        meta.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "WL_REMOVE");
        meta.getPersistentDataContainer().set(EventBridgeKeys.TARGET, PersistentDataType.STRING, uuidStr);

        it.setItemMeta(meta);
        return it;
    }

    private static void applyWhitelistMeta(SkullMeta meta, String uuidStr, String name) {
        meta.setDisplayName("§f" + name);
        meta.setLore(List.of("§7Click to remove from whitelist"));

        meta.getPersistentDataContainer().set(EventBridgeKeys.ACTION, PersistentDataType.STRING, "WL_REMOVE");
        meta.getPersistentDataContainer().set(EventBridgeKeys.TARGET, PersistentDataType.STRING, uuidStr);
    }

    private static String scopeKey(String server, String destinationId) {
        return server.toLowerCase() + "\u0000" + (destinationId == null ? "" : destinationId.toLowerCase());
    }
}