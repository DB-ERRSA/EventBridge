package com.eventbridge.hg.runtime;

import com.eventbridge.hg.HungerGamesPaper;
import com.eventbridge.hg.arena.HGArenaDefinitionPaper;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;

import java.util.*;

public final class HGArenaResetManager implements Listener {

    private final HungerGamesPaper plugin;
    private final Map<String, BlockState> originalStates = new HashMap<>();
    private final Set<String> placedBlocks = new HashSet<>();

    public HGArenaResetManager(HungerGamesPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        placedBlocks.add(key(e.getBlock().getLocation()));
    }

    @EventHandler
    public void onBurn(BlockBurnEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
    }

    @EventHandler
    public void onSpread(BlockSpreadEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        if (plugin.activeMatch() == null) return;

        for (Block block : e.blockList()) {
            if (isInArena(block.getLocation())) {
                rememberOriginal(block);
            }
        }
    }

    @EventHandler
    public void onFluidFlow(BlockFromToEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation()) && !isInArena(e.getToBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
        rememberOriginal(e.getToBlock());
    }

    @EventHandler
    public void onLeavesDecay(LeavesDecayEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
    }

    @EventHandler
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        if (plugin.activeMatch() == null) return;
        if (!isInArena(e.getBlock().getLocation())) return;

        rememberOriginal(e.getBlock());
    }

    public void resetArena() {
        for (String k : placedBlocks) {
            Location loc = fromKey(k);
            if (loc != null) {
                loc.getBlock().setType(Material.AIR, false);
            }
        }

        for (BlockState state : originalStates.values()) {
            state.update(true, false);
        }

        placedBlocks.clear();
        originalStates.clear();

        plugin.getLogger().info("[HG] Arena block changes reset.");
    }

    private void rememberOriginal(Block block) {
        String k = key(block.getLocation());

        if (placedBlocks.contains(k)) {
            return;
        }

        originalStates.putIfAbsent(k, block.getState());
    }

    private boolean isInArena(Location loc) {
        HGArenaDefinitionPaper arena = plugin.currentArena();
        if (arena == null || arena.boundsPos1 == null || arena.boundsPos2 == null || loc == null) {
            return false;
        }

        if (loc.getWorld() == null || arena.boundsPos1.getWorld() == null) return false;
        if (!loc.getWorld().equals(arena.boundsPos1.getWorld())) return false;

        int minX = Math.min(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int maxX = Math.max(arena.boundsPos1.getBlockX(), arena.boundsPos2.getBlockX());
        int minY = Math.min(arena.boundsPos1.getBlockY(), arena.boundsPos2.getBlockY());
        int maxY = Math.max(arena.boundsPos1.getBlockY(), arena.boundsPos2.getBlockY());
        int minZ = Math.min(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());
        int maxZ = Math.max(arena.boundsPos1.getBlockZ(), arena.boundsPos2.getBlockZ());

        return loc.getBlockX() >= minX && loc.getBlockX() <= maxX
                && loc.getBlockY() >= minY && loc.getBlockY() <= maxY
                && loc.getBlockZ() >= minZ && loc.getBlockZ() <= maxZ;
    }

    private String key(Location loc) {
        return loc.getWorld().getName()
                + ":" + loc.getBlockX()
                + ":" + loc.getBlockY()
                + ":" + loc.getBlockZ();
    }

    private Location fromKey(String key) {
        try {
            String[] parts = key.split(":");
            var world = plugin.getServer().getWorld(parts[0]);
            if (world == null) return null;

            return new Location(
                    world,
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3])
            );
        } catch (Exception ex) {
            return null;
        }
    }
}