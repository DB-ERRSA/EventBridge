package com.eventbridge.hg.runtime;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.*;

public final class HGLootChestManager {

    private final HungerGamesPaper plugin;
    private final List<Location> containers = new ArrayList<>();
    private final Random random = new Random();

    private final Map<String, LootTier> tiers = new HashMap<>();
    private String activeLootTier = "standard";

    public HGLootChestManager(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    public void load(File file) {
        tiers.clear();

        if (file == null || !file.exists()) {
            plugin.getLogger().warning("[HG] loot.yml not found. Using fallback loot.");
            registerFallbackTier();
            return;
        }

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection tiersSection = cfg.getConfigurationSection("tiers");

        if (tiersSection == null) {
            plugin.getLogger().warning("[HG] loot.yml missing 'tiers'. Using fallback loot.");
            registerFallbackTier();
            return;
        }

        for (String tierId : tiersSection.getKeys(false)) {
            ConfigurationSection tierSection = tiersSection.getConfigurationSection(tierId);
            if (tierSection == null) continue;

            int rollsMin = Math.max(1, tierSection.getInt("rollsMin", 3));
            int rollsMax = Math.max(rollsMin, tierSection.getInt("rollsMax", 6));

            List<LootEntry> entries = new ArrayList<>();

            for (Map<?, ?> raw : tierSection.getMapList("items")) {
                Object materialObj = raw.get("material");
                String materialName = materialObj == null ? "" : materialObj.toString().trim();
                Material material = Material.matchMaterial(materialName);

                if (material == null || material.isAir()) {
                    plugin.getLogger().warning("[HG] Bad loot material in tier " + tierId + ": " + materialName);
                    continue;
                }

                int amountMin = asInt(raw.get("amountMin"), 1);
                int amountMax = asInt(raw.get("amountMax"), amountMin);
                int weight = asInt(raw.get("weight"), 1);

                amountMin = Math.max(1, amountMin);
                amountMax = Math.max(amountMin, amountMax);
                weight = Math.max(1, weight);

                entries.add(new LootEntry(material, amountMin, amountMax, weight));
            }

            if (entries.isEmpty()) {
                plugin.getLogger().warning("[HG] Loot tier " + tierId + " has no valid items.");
                continue;
            }

            tiers.put(tierId.toLowerCase(), new LootTier(tierId.toLowerCase(), rollsMin, rollsMax, entries));
        }

        if (!tiers.containsKey("standard")) {
            plugin.getLogger().warning("[HG] loot.yml has no standard tier. Adding fallback standard tier.");
            registerFallbackTier();
        }

        plugin.getLogger().info("[HG] Loaded " + tiers.size() + " loot tiers: " + tiers.keySet());
    }

    public void scanAndFill(HGArenaDefinitionPaper arena, String lootTier) {
        containers.clear();

        if (arena == null || arena.boundsPos1 == null || arena.boundsPos2 == null) {
            plugin.getLogger().warning("[HG] Cannot scan loot containers: arena bounds missing.");
            return;
        }

        int minX = Math.min(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int maxX = Math.max(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int minY = Math.min(arena.boundsPos1.getBlockY(), arena.boundsPos2.getBlockY());
        int maxY = Math.max(arena.boundsPos1.getBlockY(), arena.boundsPos2.getBlockY());
        int minZ = Math.min(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());
        int maxZ = Math.max(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());

        var world = arena.boundsPos1.getWorld();
        if (world == null) return;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block block = world.getBlockAt(x, y, z);

                    if (block.getType() == Material.CHEST
                            || block.getType() == Material.TRAPPED_CHEST
                            || block.getType() == Material.BARREL) {
                        containers.add(block.getLocation());
                    }
                }
            }
        }

        String tier = normalizeTier(lootTier);
        this.activeLootTier = tier;

        fillAll(tier);

        plugin.getLogger().info("[HG] Scanned and filled " + containers.size()
                + " loot containers using tier=" + tier + ".");
    }

    public void scanAndFill(HGArenaDefinitionPaper arena) {
        scanAndFill(arena, "standard");
    }

    public void refill() {
        fillAll(activeLootTier);
        plugin.getLogger().info("[HG] Refilled " + containers.size()
                + " loot containers using tier=" + activeLootTier + ".");
    }

    public void clearContainers() {
        for (Location loc : containers) {
            Inventory inv = inventoryAt(loc);
            if (inv != null) inv.clear();
        }
    }

    private void fillAll(String lootTier) {
        LootTier tier = tiers.getOrDefault(normalizeTier(lootTier), tiers.get("standard"));

        if (tier == null) {
            plugin.getLogger().warning("[HG] No loot tier available. Chests not filled.");
            return;
        }

        for (Location loc : containers) {
            Inventory inv = inventoryAt(loc);
            if (inv == null) continue;

            inv.clear();

            int rolls = tier.rollsMin + random.nextInt((tier.rollsMax - tier.rollsMin) + 1);

            for (int i = 0; i < rolls; i++) {
                ItemStack item = rollItem(tier);
                if (item == null) continue;

                int slot = random.nextInt(inv.getSize());
                inv.setItem(slot, item);
            }
        }
    }

    private ItemStack rollItem(LootTier tier) {
        if (tier == null || tier.entries.isEmpty()) return null;

        int totalWeight = 0;
        for (LootEntry entry : tier.entries) {
            totalWeight += entry.weight;
        }

        int roll = random.nextInt(totalWeight) + 1;
        int running = 0;

        for (LootEntry entry : tier.entries) {
            running += entry.weight;

            if (roll <= running) {
                int amount = entry.amountMin + random.nextInt((entry.amountMax - entry.amountMin) + 1);
                return new ItemStack(entry.material, amount);
            }
        }

        LootEntry fallback = tier.entries.get(0);
        return new ItemStack(fallback.material, fallback.amountMin);
    }

    private String normalizeTier(String lootTier) {
        String tier = lootTier == null || lootTier.isBlank()
                ? "standard"
                : lootTier.trim().toLowerCase();

        if (!tiers.containsKey(tier)) {
            plugin.getLogger().warning("[HG] Unknown loot tier '" + tier + "'. Falling back to standard.");
            return "standard";
        }

        return tier;
    }

    private Inventory inventoryAt(Location loc) {
        if (loc == null || loc.getBlock() == null) return null;

        if (loc.getBlock().getState() instanceof Chest chest) {
            return chest.getBlockInventory();
        }

        if (loc.getBlock().getState() instanceof Barrel barrel) {
            return barrel.getInventory();
        }

        return null;
    }

    private void registerFallbackTier() {
        List<LootEntry> entries = List.of(
                new LootEntry(Material.WOODEN_SWORD, 1, 1, 10),
                new LootEntry(Material.STONE_AXE, 1, 1, 6),
                new LootEntry(Material.BOW, 1, 1, 4),
                new LootEntry(Material.ARROW, 8, 16, 8),
                new LootEntry(Material.COOKED_BEEF, 2, 5, 10),
                new LootEntry(Material.GOLDEN_APPLE, 1, 1, 1)
        );

        tiers.put("standard", new LootTier("standard", 3, 6, entries));
    }

    private int asInt(Object value, int fallback) {
        if (value == null) return fallback;

        if (value instanceof Number number) {
            return number.intValue();
        }

        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private record LootTier(
            String id,
            int rollsMin,
            int rollsMax,
            List<LootEntry> entries
    ) {}

    private record LootEntry(
            Material material,
            int amountMin,
            int amountMax,
            int weight
    ) {}
}